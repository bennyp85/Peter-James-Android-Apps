package com.stepstone.ui

import com.stepstone.core.audio.FoleyFeedback
import com.stepstone.core.graph.DelaunayPlanarGraphGenerator
import com.stepstone.core.model.LandmarkIconType
import com.stepstone.core.model.LandmarkNode
import com.stepstone.core.model.Player
import com.stepstone.core.model.TurnPhase
import com.stepstone.data.BoardLayoutRepository
import com.stepstone.data.LayoutStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StepStoneViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private class FakeLayoutStorage : LayoutStorage {
        var stored: List<LandmarkNode> = DelaunayPlanarGraphGenerator.defaultBedsideNodes()
        var saveCount = 0
        override suspend fun loadNodes(): List<LandmarkNode> = stored
        override suspend fun saveNodes(nodes: List<LandmarkNode>) {
            stored = nodes
            saveCount++
        }
    }

    private class RecordingFoley : FoleyFeedback {
        var lockCompleteCalls = 0
        var snapTokCalls = 0
        var turnSignatures = mutableListOf<Player>()
        override fun playDragFrictionLoop(velocityNorm: Float, normX: Float) {}
        override fun playNodeLockTone(progress: Float, normX: Float) {
            if (progress >= 1.0f) lockCompleteCalls++
        }
        override fun playStoneSnapTok(normX: Float) { snapTokCalls++ }
        override fun playTurnSignature(player: Player, normX: Float) { turnSignatures.add(player) }
        override fun stopAll() {}
        override fun pauseAudio() {}
        override fun resumeAudio() {}
        override fun release() {}
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun completing2SecondHoldClaimsNodeAndPassesTurn() = runTest {
        val vm = StepStoneViewModel(FakeLayoutStorage(), RecordingFoley())
        advanceUntilIdle()

        val firstNode = vm.gameState.value.nodes.first()
        vm.beginNodeHold(firstNode.id)
        assertEquals(TurnPhase.HOLDING_NODE, vm.gameState.value.turnPhase)

        vm.updateNodeHoldProgress(firstNode.id, 0.5f)
        assertEquals(0.5f, vm.gameState.value.nodes.first().holdProgress, 1e-4f)

        vm.updateNodeHoldProgress(firstNode.id, 1.0f)
        val after = vm.gameState.value
        assertEquals(Player.PATIENT, after.nodes.first().owner)
        assertEquals(Player.VOLUNTEER, after.currentTurn)
        assertEquals(TurnPhase.IDLE_SIGHTLINE_SELECTION, after.turnPhase)
    }

    @Test
    fun earlyReleaseDecaysProgressWithoutClaimingNode() = runTest {
        val vm = StepStoneViewModel(FakeLayoutStorage(), RecordingFoley())
        advanceUntilIdle()

        val firstNode = vm.gameState.value.nodes.first()
        vm.beginNodeHold(firstNode.id)
        vm.updateNodeHoldProgress(firstNode.id, 0.6f)
        vm.cancelNodeHold()

        assertEquals(TurnPhase.IDLE_SIGHTLINE_SELECTION, vm.gameState.value.turnPhase)
        vm.tickHoldDecay(0.075f)
        assertEquals(0.1f, vm.gameState.value.nodes.first().holdProgress, 1e-4f)
        vm.tickHoldDecay(0.075f)
        assertEquals(0f, vm.gameState.value.nodes.first().holdProgress, 1e-4f)
        assertEquals(null, vm.gameState.value.nodes.first().owner)
    }

    @Test
    fun calibrationEnforces5To7NodesAndPersistsOnLock() = runTest {
        val storage = FakeLayoutStorage()
        val foley = RecordingFoley()
        val vm = StepStoneViewModel(storage, foley)
        advanceUntilIdle()

        vm.updateCalibrationHold(1.0f)
        assertTrue(vm.gameState.value.isCalibrating)
        assertEquals(6, vm.gameState.value.nodes.size)

        vm.addCalibrationLandmark(LandmarkIconType.CLOCK)
        assertEquals(7, vm.gameState.value.nodes.size)

        // Cannot exceed 7
        vm.addCalibrationLandmark(LandmarkIconType.WINDOW)
        assertEquals(7, vm.gameState.value.nodes.size)

        // Remove down to 5, cannot remove below 5
        vm.removeCalibrationNode(vm.gameState.value.nodes.last().id)
        vm.removeCalibrationNode(vm.gameState.value.nodes.last().id)
        assertEquals(5, vm.gameState.value.nodes.size)
        vm.removeCalibrationNode(vm.gameState.value.nodes.last().id)
        assertEquals(5, vm.gameState.value.nodes.size)

        vm.lockCalibrationAndStartPlay()
        advanceUntilIdle()

        assertFalse(vm.gameState.value.isCalibrating)
        assertEquals(1, storage.saveCount)
        assertEquals(5, storage.stored.size)
    }

    @Test
    fun layoutCodecRoundTripsCleanly() {
        val original = DelaunayPlanarGraphGenerator.defaultBedsideNodes()
        val encoded = BoardLayoutRepository.encodeNodes(original)
        val decoded = BoardLayoutRepository.decodeNodes(encoded)
        assertEquals(original.size, decoded?.size)
        for (i in original.indices) {
            assertEquals(original[i].id, decoded!![i].id)
            assertEquals(original[i].iconType, decoded[i].iconType)
            assertEquals(original[i].normX, decoded[i].normX, 1e-3f)
            assertEquals(original[i].normY, decoded[i].normY, 1e-3f)
        }
    }
}
