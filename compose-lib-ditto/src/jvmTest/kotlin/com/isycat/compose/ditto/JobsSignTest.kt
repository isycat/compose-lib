package com.isycat.compose.ditto

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import kotlin.test.Test

/** What the status line says of jobs that have ended, where the program can take them off the list. */
@OptIn(ExperimentalTestApi::class)
class JobsSignTest {
    private var jobs by mutableStateOf(emptyList<Job>())

    private fun ComposeUiTest.shown(vararg first: Job) {
        jobs = first.toList()
        setContent { DittoTheme { JobsSign(jobs) { jobs = jobs.filter { it.state == Job.State.Running } } } }
    }

    private fun ComposeUiTest.assertSays(text: String, times: Int = 1) = onAllNodesWithText(text).assertCountEquals(times)

    @Test
    fun aJobsNameGoesOnceItIsDoneOrStopped() = runComposeUiTest {
        for (end in listOf(Job.State.Done, Job.State.Stopped)) {
            if (end == Job.State.Done) shown(Job("Compile the game code")) else jobs = listOf(Job("Compile the game code"))
            waitForIdle()
            assertSays("Compile the game code")
            jobs = listOf(Job("Compile the game code", end))
            waitForIdle()
            assertSays("Compile the game code", 0)
            assertSays("Nothing is running", 0)
        }
    }

    @Test
    fun aFailureStaysUntilItIsDismissed() = runComposeUiTest {
        shown(Job("Exporting hinge.step", Job.State.Failed, why = "The disk is full.", onDismiss = { jobs = jobs.drop(1) }), Job("Reading gearbox.step"))
        assertSays("Reading gearbox.step")
        jobs = listOf(jobs[0], Job("Reading gearbox.step", Job.State.Done))
        waitForIdle()
        assertSays("Reading gearbox.step", 0)
        onNodeWithText("Exporting hinge.step").performClick()
        assertSays("The disk is full.")
        assertSays("Reading gearbox.step")
        jobs = jobs.drop(1)
        waitForIdle()
        assertSays("Exporting hinge.step", 0)
    }

    @Test
    fun anOpenListStaysAsItsLastJobEnds() = runComposeUiTest {
        shown(Job("Reading gearbox.step"))
        onNodeWithText("Reading gearbox.step").performClick()
        jobs = listOf(Job("Reading gearbox.step", Job.State.Done, about = "12 parts"))
        waitForIdle()
        assertSays("Earlier")
        assertSays("Reading gearbox.step")
        assertSays("12 parts")
    }
}
