package com.b84f2246.luxmeter.viewmodel

import android.app.Application
import com.b84f2246.luxmeter.sensor.FakeLightSensor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LuxViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(
        sensor: FakeLightSensor = FakeLightSensor(),
        multiplier: Float = 1f,
        offset: Float = 0f
    ): LuxViewModel = LuxViewModel(Application(), sensor).apply {
        updateCalibration(multiplier, offset)
    }

    @Test
    fun initialState_isIdleWhenSensorIsAvailable() {
        val vm = createViewModel()

        assertEquals(MeasurementState.IDLE, vm.measurementState.value)
        assertFalse(vm.isRunning.value)
        assertNull(vm.currentLux.value)
        assertNull(vm.minLux.value)
        assertNull(vm.avgLux.value)
        assertNull(vm.maxLux.value)
        assertTrue(vm.history.value.isEmpty())
    }

    @Test
    fun missingSensor_isUnavailableAndCannotStart() {
        val sensor = FakeLightSensor(isAvailable = false)
        val vm = createViewModel(sensor)

        assertEquals(MeasurementState.SENSOR_UNAVAILABLE, vm.measurementState.value)

        vm.toggleRunning()

        assertEquals(MeasurementState.SENSOR_UNAVAILABLE, vm.measurementState.value)
        assertFalse(vm.isRunning.value)
        assertEquals(0, sensor.startCalls)
        assertNull(vm.currentLux.value)
        assertTrue(vm.history.value.isEmpty())
    }

    @Test
    fun registrationFailure_isUnavailableAndDoesNotPretendToRun() {
        val sensor = FakeLightSensor(startResult = false)
        val vm = createViewModel(sensor)

        vm.toggleRunning()

        assertEquals(MeasurementState.SENSOR_UNAVAILABLE, vm.measurementState.value)
        assertFalse(vm.isRunning.value)
        assertNull(vm.currentLux.value)
        assertTrue(vm.history.value.isEmpty())
    }

    @Test
    fun start_waitsForRealSampleAndNeverRecordsCalibrationOffsetAsPlaceholder() {
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor, multiplier = 2f, offset = 10f)

        vm.toggleRunning()

        assertEquals(MeasurementState.WAITING_FOR_READING, vm.measurementState.value)
        assertTrue(vm.isRunning.value)
        assertTrue(sensor.isRegistered)
        assertNull(vm.currentLux.value)
        assertNull(vm.minLux.value)
        assertNull(vm.avgLux.value)
        assertNull(vm.maxLux.value)
        assertTrue(vm.history.value.isEmpty())
    }

    @Test
    fun firstSample_recordsCalibratedValueAndEntersMeasuring() {
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor, multiplier = 2f, offset = 10f)
        vm.toggleRunning()

        sensor.emit(100f)

        assertEquals(MeasurementState.MEASURING, vm.measurementState.value)
        assertEquals(210f, vm.currentLux.value!!, 0f)
        assertEquals(1, vm.history.value.size)
        assertEquals(210f, vm.history.value.single().lux, 0f)
        assertEquals(210f, vm.minLux.value!!, 0f)
        assertEquals(210f, vm.avgLux.value!!, 0f)
        assertEquals(210f, vm.maxLux.value!!, 0f)
    }

    @Test
    fun samples_updateCurrentHistoryAndStats() {
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor)
        vm.toggleRunning()

        sensor.emit(100f)
        sensor.emit(300f)
        sensor.emit(200f)

        assertEquals(MeasurementState.MEASURING, vm.measurementState.value)
        assertEquals(200f, vm.currentLux.value!!, 0f)
        assertEquals(3, vm.history.value.size)
        assertEquals(100f, vm.minLux.value!!, 0f)
        assertEquals(200f, vm.avgLux.value!!, 0f)
        assertEquals(300f, vm.maxLux.value!!, 0f)
    }

    @Test
    fun stop_retainsLastReadingAndHistory_butIgnoresLaterEvents() {
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor)
        vm.toggleRunning()
        sensor.emit(123f)
        sensor.emit(150f)
        val historyBeforeStop = vm.history.value

        vm.toggleRunning()

        assertEquals(MeasurementState.STOPPED, vm.measurementState.value)
        assertFalse(vm.isRunning.value)
        assertFalse(sensor.isRegistered)
        assertTrue(sensor.stopCalls > 0)
        assertEquals(150f, vm.currentLux.value!!, 0f)
        assertEquals(historyBeforeStop, vm.history.value)
        assertEquals(123f, vm.minLux.value!!, 0f)
        assertEquals(150f, vm.maxLux.value!!, 0f)

        sensor.emit(999f)

        assertEquals(MeasurementState.STOPPED, vm.measurementState.value)
        assertEquals(150f, vm.currentLux.value!!, 0f)
        assertEquals(historyBeforeStop, vm.history.value)
    }

    @Test
    fun stopWhileWaitingWithoutAnyReading_returnsToIdleInsteadOfStopped() {
        val vm = createViewModel()
        vm.toggleRunning()
        assertEquals(MeasurementState.WAITING_FOR_READING, vm.measurementState.value)

        vm.toggleRunning()

        assertEquals(MeasurementState.IDLE, vm.measurementState.value)
        assertFalse(vm.isRunning.value)
        assertNull(vm.currentLux.value)
        assertTrue(vm.history.value.isEmpty())
    }

    @Test
    fun restart_waitsForFreshReadingAndDoesNotReuseStaleRawValue() {
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor)
        vm.toggleRunning()
        sensor.emit(80f)
        vm.toggleRunning()
        val retainedHistory = vm.history.value

        vm.toggleRunning()

        assertEquals(MeasurementState.WAITING_FOR_READING, vm.measurementState.value)
        assertTrue(vm.isRunning.value)
        assertEquals(retainedHistory, vm.history.value)
        assertEquals(80f, vm.currentLux.value!!, 0f)

        sensor.emit(42f)

        assertEquals(MeasurementState.MEASURING, vm.measurementState.value)
        assertEquals(42f, vm.currentLux.value!!, 0f)
        assertEquals(2, vm.history.value.size)
        assertEquals(42f, vm.history.value.last().lux, 0f)
    }

    @Test
    fun clearWhileMeasuring_usesOnlyLatestRealReadingAsNewSeed() {
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor)
        vm.toggleRunning()
        sensor.emit(100f)
        sensor.emit(125f)

        vm.clearData()

        assertEquals(MeasurementState.MEASURING, vm.measurementState.value)
        assertEquals(125f, vm.currentLux.value!!, 0f)
        assertEquals(2, vm.history.value.size)
        assertTrue(vm.history.value.all { it.lux == 125f })
        assertEquals(125f, vm.minLux.value!!, 0f)
        assertEquals(125f, vm.avgLux.value!!, 0f)
        assertEquals(125f, vm.maxLux.value!!, 0f)
    }

    @Test
    fun clearWhileWaiting_removesRetainedDataAndKeepsWaiting() {
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor)
        vm.toggleRunning()
        sensor.emit(75f)
        vm.toggleRunning()
        vm.toggleRunning()
        assertEquals(MeasurementState.WAITING_FOR_READING, vm.measurementState.value)

        vm.clearData()

        assertEquals(MeasurementState.WAITING_FOR_READING, vm.measurementState.value)
        assertTrue(vm.isRunning.value)
        assertTrue(vm.history.value.isEmpty())
        assertNull(vm.currentLux.value)
        assertNull(vm.minLux.value)
        assertNull(vm.avgLux.value)
        assertNull(vm.maxLux.value)
    }

    @Test
    fun clearWhileStopped_returnsToIdleAndDropsDisplayedValues() {
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor)
        vm.toggleRunning()
        sensor.emit(75f)
        vm.toggleRunning()
        assertEquals(MeasurementState.STOPPED, vm.measurementState.value)

        vm.clearData()

        assertEquals(MeasurementState.IDLE, vm.measurementState.value)
        assertFalse(vm.isRunning.value)
        assertTrue(vm.history.value.isEmpty())
        assertNull(vm.currentLux.value)
        assertNull(vm.minLux.value)
        assertNull(vm.avgLux.value)
        assertNull(vm.maxLux.value)
        assertTrue(sensor.stopCalls > 0)
    }
}
