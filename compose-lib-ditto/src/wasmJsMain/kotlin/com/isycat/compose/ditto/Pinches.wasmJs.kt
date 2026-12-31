@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.isycat.compose.ditto

import androidx.compose.ui.input.pointer.PointerEvent
import kotlin.math.exp

// Browsers send a touchpad's pinch as a wheel event with Ctrl set though no Ctrl key is held, its delta the hundredfold
// logarithm of how far the fingers went. A listener that hears each one before Compose does keeps it, for the event
// Compose is handling to read. Safari has gesture events of its own instead, each of which goes on as such a wheel event;
// on a touch screen they come beside the fingers' own events, and are left alone.
public actual fun takePinches(): Unit = js(
    """{
        if (globalThis.dittoPinch !== undefined) return;
        globalThis.dittoPinch = 0;
        // The browser's own zoom by two fingers, over a program that is the whole page: they reach the program alone.
        if (document.body.shadowRoot) document.body.style.touchAction = 'none';
        // A program that is one element of a larger page leaves the rest of that page its own zoom.
        const overProgram = (e) => !!document.body.shadowRoot || e.composedPath().some((node) => node instanceof HTMLCanvasElement);
        let held = false;
        const keys = (e) => { held = e.ctrlKey; };
        for (const type of ['keydown', 'keyup', 'pointermove', 'pointerdown']) window.addEventListener(type, keys, { capture: true, passive: true });
        window.addEventListener('wheel', (e) => {
            globalThis.dittoPinch = e.ctrlKey && !held ? e.deltaY : 0;
            if (e.ctrlKey && e.cancelable && overProgram(e)) e.preventDefault();
        }, { capture: true, passive: false });
        if (navigator.maxTouchPoints > 0) return;
        let scale = 1;
        window.addEventListener('gesturestart', (e) => { if (overProgram(e)) e.preventDefault(); scale = e.scale; }, { capture: true, passive: false });
        window.addEventListener('gestureend', (e) => { if (overProgram(e)) e.preventDefault(); }, { capture: true, passive: false });
        window.addEventListener('gesturechange', (e) => {
            // The program's own listener has made a wheel event of it already.
            if (e.defaultPrevented || !overProgram(e)) return;
            e.preventDefault();
            const deltaY = -100 * Math.log(e.scale / scale);
            scale = e.scale;
            e.composedPath()[0].dispatchEvent(new WheelEvent('wheel', {
                deltaY, ctrlKey: true, clientX: e.clientX, clientY: e.clientY, bubbles: true, composed: true, cancelable: true,
            }));
        }, { capture: true, passive: false });
    }""",
)

public actual fun PointerEvent.touchpadZoom(): Float = exp(-pinchDelta() / 100).toFloat()

private fun pinchDelta(): Double = js("globalThis.dittoPinch ?? 0")
