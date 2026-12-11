package com.example.blogadmin.ui.components

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ToastHostStateTest {

    @Test
    fun messageClearsAfterDuration() = runTest {
        val state = ToastHostState(this)
        state.show("文章已发布", durationMs = 1000)
        assertEquals("文章已发布", state.message)
        advanceTimeBy(999)
        assertEquals("文章已发布", state.message)
        advanceTimeBy(2)
        assertNull(state.message)
    }

    @Test
    fun newMessageReplacesTheOldOneAndRestartsTheTimer() = runTest {
        val state = ToastHostState(this)
        state.show("第一条", durationMs = 1000)
        advanceTimeBy(500)
        state.show("第二条", durationMs = 1000)
        assertEquals("第二条", state.message)
        advanceTimeBy(600)
        assertEquals("第二条", state.message)
        advanceTimeBy(500)
        assertNull(state.message)
    }

    /** 调用方随页面销毁（协程被取消）时，提示仍然按时消失，不会一直留在屏幕上。 */
    @Test
    fun messageClearsEvenIfCallerIsCancelled() = runTest {
        val state = ToastHostState(this)
        val caller = CoroutineScope(coroutineContext + Job())
        caller.launch { state.show("文章已发布", durationMs = 1000) }
        runCurrent()
        caller.cancel()
        advanceTimeBy(1001)
        assertNull(state.message)
    }
}
