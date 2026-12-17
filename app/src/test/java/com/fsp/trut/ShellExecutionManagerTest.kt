package com.fsp.trut

import com.fsp.trut.shizuku.BinaryDeployer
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
    fun testBinaryDeployerConstants() {
        assertEquals("gt6t_timer", BinaryDeployer.ASSET_BINARY_NAME)
        assertEquals("/data/local/tmp/gt6t_timer", BinaryDeployer.DEST_BINARY_PATH)
    }

    @Test
    fun testProfileSelection() {
        assertEquals(
            "gt6t-1200",
            BinaryDeployer.profileLabelForKernel("6.1.141-android14-11-o-gf61012bbfa24")
        )
        assertEquals(
            "gt6t-1310",
            BinaryDeployer.profileLabelForKernel("6.1.157-android14-11-o-g00d81d97d759")
        )
        assertEquals(
            "gt6t-1320",
            BinaryDeployer.profileLabelForKernel("6.1.157-android14-11-o-g81a959b30460")
        )
        assertEquals(
            "gt6t-cos17",
            BinaryDeployer.profileLabelForKernel("6.1.157-android14-11-o-gfa18a61ca1b1")
        )
        assertEquals(
            BinaryDeployer.UNKNOWN_PROFILE_LABEL,
            BinaryDeployer.profileLabelForKernel("6.1.999-android14-11-o-deadbeef")
        )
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
