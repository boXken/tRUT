package com.fsp.trut

import com.fsp.trut.shizuku.ShellExecutionManager
import com.fsp.trut.ui.BinaryDeploymentStatus
import com.fsp.trut.ui.MainUiState
import com.fsp.trut.ui.ShizukuPermissionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShellExecutionManagerTest {

    @Test
    fun testShellExecutionManagerConstants() {
        assertEquals("/data/local/tmp/fps target", ShellExecutionManager.TARGET_COMMAND)
        assertEquals("nohup /data/local/tmp/fps fake > /data/local/tmp/fps_fake.log 2>&1 &", ShellExecutionManager.FAKE_DETACHED_COMMAND)
    }

    @Test
    fun testMainUiStateDefaults() {
        val state = MainUiState()
        assertEquals(ShizukuPermissionStatus.NOT_AVAILABLE, state.shizukuPermissionState)
        assertFalse(state.isUserServiceBound)
        assertEquals(BinaryDeploymentStatus.NotDeployed, state.binaryDeploymentState)
        assertFalse(state.isExecuting)
        assertFalse(state.isDebugEnabled)
        assertNotNull(state.logs)
    }

    @Test
    fun testMainUiStateWithDebugEnabled() {
        val state = MainUiState(isDebugEnabled = true)
        assertTrue(state.isDebugEnabled)
    }
}
