package com.b84f2246.luxmeter.viewmodel

import android.app.Application
import com.b84f2246.luxmeter.sensor.FakeLightSensor
import com.b84f2246.luxmeter.sensor.SamplingRate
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
        offset: Float = 0f,
        clock: () -> Long = { System.currentTimeMillis() }
    ): LuxViewModel = LuxViewModel(Application(), sensor, clock).apply {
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
        var now = 1_000_000L
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor, clock = { now })
        vm.toggleRunning()

        sensor.emit(100f)
        now += 1_000L
        sensor.emit(300f)
        now += 1_000L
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
    fun restart_clearsPreviousSessionAndWaitsForFreshReading() {
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor)
        vm.toggleRunning()
        sensor.emit(80f)
        vm.toggleRunning()
        val retainedHistory = vm.history.value

        vm.toggleRunning()

        assertEquals(MeasurementState.WAITING_FOR_READING, vm.measurementState.value)
        assertTrue(vm.isRunning.value)
        assertEquals(1, retainedHistory.size)
        assertTrue(vm.history.value.isEmpty())
        assertNull(vm.currentLux.value)
        assertNull(vm.minLux.value)
        assertNull(vm.avgLux.value)
        assertNull(vm.maxLux.value)

        sensor.emit(42f)

        assertEquals(MeasurementState.MEASURING, vm.measurementState.value)
        assertEquals(42f, vm.currentLux.value!!, 0f)
        assertEquals(1, vm.history.value.size)
        assertEquals(42f, vm.history.value.single().lux, 0f)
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

    @Test
    fun calibrationChangeWhileMeasuring_recomputesCurrentHistoryAndStatsTogether() {
        var now = 1_000_000L
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor, multiplier = 2f, offset = 10f, clock = { now })
        vm.toggleRunning()
        sensor.emit(100f)
        now += 10_000L
        sensor.emit(200f)
        val timestampsBefore = vm.history.value.map { it.timestamp }
        assertEquals(listOf(210f, 410f), vm.history.value.map { it.lux })

        now += 10_000L
        vm.updateCalibration(0.5f, -5f)

        assertEquals(MeasurementState.MEASURING, vm.measurementState.value)
        assertEquals(95f, vm.currentLux.value!!, 0f)
        assertEquals(listOf(45f, 95f), vm.history.value.map { it.lux })
        assertEquals(timestampsBefore, vm.history.value.map { it.timestamp })
        assertEquals(45f, vm.minLux.value!!, 0f)
        assertEquals(70f, vm.avgLux.value!!, 0f)
        assertEquals(95f, vm.maxLux.value!!, 0f)
    }

    @Test
    fun calibrationChangeWhileStopped_updatesRetainedLastReadingToo() {
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor, multiplier = 2f, offset = 10f)
        vm.toggleRunning()
        sensor.emit(100f)
        vm.toggleRunning()
        assertEquals(MeasurementState.STOPPED, vm.measurementState.value)

        vm.updateCalibration(3f, 1f)

        assertEquals(MeasurementState.STOPPED, vm.measurementState.value)
        assertEquals(301f, vm.currentLux.value!!, 0f)
        assertEquals(listOf(301f), vm.history.value.map { it.lux })
        assertEquals(301f, vm.minLux.value!!, 0f)
        assertEquals(301f, vm.avgLux.value!!, 0f)
        assertEquals(301f, vm.maxLux.value!!, 0f)
    }

    @Test
    fun restartAfterCalibrationChange_waitsEmptyThenAppliesLatestCalibrationToFreshSample() {
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor)
        vm.toggleRunning()
        sensor.emit(100f)
        vm.toggleRunning()
        vm.updateCalibration(2f, 5f)
        assertEquals(MeasurementState.STOPPED, vm.measurementState.value)
        assertEquals(205f, vm.currentLux.value!!, 0f)
        assertEquals(listOf(205f), vm.history.value.map { it.lux })

        vm.toggleRunning()
        assertEquals(MeasurementState.WAITING_FOR_READING, vm.measurementState.value)
        assertNull(vm.currentLux.value)
        assertTrue(vm.history.value.isEmpty())
        vm.updateCalibration(3f, 0f)
        assertNull(vm.currentLux.value)
        assertNull(vm.minLux.value)
        assertNull(vm.avgLux.value)
        assertNull(vm.maxLux.value)
        assertTrue(vm.history.value.isEmpty())

        sensor.emit(50f)
        assertEquals(MeasurementState.MEASURING, vm.measurementState.value)
        assertEquals(150f, vm.currentLux.value!!, 0f)
        assertEquals(listOf(150f), vm.history.value.map { it.lux })
        assertEquals(150f, vm.minLux.value!!, 0f)
        assertEquals(150f, vm.avgLux.value!!, 0f)
        assertEquals(150f, vm.maxLux.value!!, 0f)
    }

    @Test
    fun calibrationChangeAfterClearedData_doesNotResurrectOldReadings() {
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor)
        vm.toggleRunning()
        sensor.emit(100f)
        vm.toggleRunning()
        vm.clearData()
        assertEquals(MeasurementState.IDLE, vm.measurementState.value)

        vm.updateCalibration(5f, 20f)

        assertEquals(MeasurementState.IDLE, vm.measurementState.value)
        assertNull(vm.currentLux.value)
        assertNull(vm.minLux.value)
        assertNull(vm.avgLux.value)
        assertNull(vm.maxLux.value)
        assertTrue(vm.history.value.isEmpty())
    }

    @Test
    fun chartTicker_runsOnlyWhileChartIsVisibleAndMeasurementIsRunning() {
        var now = 1_000L
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor, clock = { now })

        vm.toggleRunning()
        dispatcher.scheduler.runCurrent()
        // 「开始」会把时间轴重置到开始时刻，但图表不可见时不启动 ticker。
        assertEquals(1_000L, vm.chartTick.value)

        now = 1_500L
        dispatcher.scheduler.advanceTimeBy(100)
        dispatcher.scheduler.runCurrent()
        assertEquals(1_000L, vm.chartTick.value)

        vm.setChartVisible(true)
        dispatcher.scheduler.runCurrent()
        assertEquals(1_500L, vm.chartTick.value)

        now = 1_516L
        dispatcher.scheduler.advanceTimeBy(16)
        dispatcher.scheduler.runCurrent()
        assertEquals(1_516L, vm.chartTick.value)

        vm.setChartVisible(false)
        now = 5_000L
        dispatcher.scheduler.advanceTimeBy(1_000)
        dispatcher.scheduler.runCurrent()
        assertEquals(1_516L, vm.chartTick.value)

        vm.setChartVisible(true)
        dispatcher.scheduler.runCurrent()
        assertEquals(5_000L, vm.chartTick.value)

        vm.toggleRunning()
    }

    @Test
    fun samplesKeepRecordingWhileChartHidden_andCatchUpWhenVisibleAgain() {
        var now = 1_000L
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor, clock = { now })
        vm.setChartVisible(true)
        vm.toggleRunning()
        dispatcher.scheduler.runCurrent()
        sensor.emit(100f)

        vm.setChartVisible(false)
        val frozenTick = vm.chartTick.value
        now = 2_000L
        sensor.emit(200f)
        now = 3_000L
        sensor.emit(300f)
        dispatcher.scheduler.advanceTimeBy(1_000)
        dispatcher.scheduler.runCurrent()

        // 图表没有刷新，但测量状态、当前值和历史仍在后台持续更新。
        assertEquals(frozenTick, vm.chartTick.value)
        assertEquals(MeasurementState.MEASURING, vm.measurementState.value)
        assertEquals(300f, vm.currentLux.value!!, 0f)
        assertEquals(listOf(100f, 200f, 300f), vm.history.value.map { it.lux })
        assertEquals(100f, vm.minLux.value!!, 0f)
        assertEquals(150f, vm.avgLux.value!!, 0f)
        assertEquals(300f, vm.maxLux.value!!, 0f)

        now = 4_000L
        vm.setChartVisible(true)
        dispatcher.scheduler.runCurrent()

        assertEquals(4_000L, vm.chartTick.value)
        assertEquals(listOf(100f, 200f, 300f), vm.history.value.map { it.lux })
        assertEquals(200f, vm.avgLux.value!!, 0f)
        vm.toggleRunning()
    }

    @Test
    fun stoppingMeasurement_stopsTickerEvenIfChartStaysVisible() {
        var now = 1_000L
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor, clock = { now })
        vm.setChartVisible(true)
        vm.toggleRunning()
        dispatcher.scheduler.runCurrent()

        vm.toggleRunning()
        now = 9_000L
        dispatcher.scheduler.advanceTimeBy(1_000)
        dispatcher.scheduler.runCurrent()

        assertEquals(MeasurementState.IDLE, vm.measurementState.value)
        assertEquals(1_000L, vm.chartTick.value)
        assertEquals(1, sensor.stopCalls)
        assertFalse(sensor.isRegistered)
    }

    @Test
    fun defaultSamplingRate_isStandard() {
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor)

        vm.toggleRunning()

        assertEquals(SamplingRate.STANDARD, sensor.activeSamplingRate)
        assertEquals(listOf(SamplingRate.STANDARD), sensor.requestedSamplingRates)
        vm.toggleRunning()
    }

    @Test
    fun samplingRateChosenBeforeStart_isUsedForRegistration() {
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor)

        vm.updateSamplingRate(SamplingRate.POWER_SAVING)
        assertEquals(0, sensor.startCalls)

        vm.toggleRunning()

        assertEquals(SamplingRate.POWER_SAVING, sensor.activeSamplingRate)
        assertEquals(listOf(SamplingRate.POWER_SAVING), sensor.requestedSamplingRates)
        vm.toggleRunning()
    }

    @Test
    fun samplingRateChangeWhileMeasuring_reRegistersImmediatelyAndKeepsHistoryAndState() {
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor)
        vm.toggleRunning()
        sensor.emit(100f)
        assertEquals(MeasurementState.MEASURING, vm.measurementState.value)

        vm.updateSamplingRate(SamplingRate.FAST)

        assertEquals(2, sensor.startCalls)
        assertTrue(sensor.isRegistered)
        assertEquals(SamplingRate.FAST, sensor.activeSamplingRate)
        assertEquals(MeasurementState.MEASURING, vm.measurementState.value)
        assertTrue(vm.isRunning.value)
        assertEquals(100f, vm.currentLux.value!!, 0f)
        assertEquals(listOf(100f), vm.history.value.map { it.lux })

        sensor.emit(250f)
        assertEquals(listOf(100f, 250f), vm.history.value.map { it.lux })
        assertEquals(250f, vm.currentLux.value!!, 0f)
        vm.toggleRunning()
    }

    @Test
    fun samplingRateChangeWhileWaiting_keepsWaitingForFirstSample() {
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor)
        vm.toggleRunning()
        assertEquals(MeasurementState.WAITING_FOR_READING, vm.measurementState.value)

        vm.updateSamplingRate(SamplingRate.FASTEST)

        assertEquals(SamplingRate.FASTEST, sensor.activeSamplingRate)
        assertEquals(MeasurementState.WAITING_FOR_READING, vm.measurementState.value)
        assertTrue(vm.isRunning.value)
        assertTrue(vm.history.value.isEmpty())
        assertNull(vm.currentLux.value)

        sensor.emit(42f)
        assertEquals(MeasurementState.MEASURING, vm.measurementState.value)
        assertEquals(42f, vm.currentLux.value!!, 0f)
        vm.toggleRunning()
    }

    @Test
    fun samplingRateChangeWhileStopped_doesNotRegisterUntilStartedAgain() {
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor)
        vm.toggleRunning()
        sensor.emit(80f)
        vm.toggleRunning()
        assertEquals(1, sensor.startCalls)

        vm.updateSamplingRate(SamplingRate.FASTEST)

        assertEquals(1, sensor.startCalls)
        assertFalse(sensor.isRegistered)
        assertEquals(MeasurementState.STOPPED, vm.measurementState.value)

        vm.toggleRunning()

        assertEquals(SamplingRate.FASTEST, sensor.activeSamplingRate)
        assertEquals(MeasurementState.WAITING_FOR_READING, vm.measurementState.value)
        vm.toggleRunning()
    }

    @Test
    fun unchangedSamplingRate_doesNotReRegisterRunningSensor() {
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor)
        vm.toggleRunning()

        vm.updateSamplingRate(SamplingRate.DEFAULT)

        assertEquals(1, sensor.startCalls)
        assertEquals(SamplingRate.DEFAULT, sensor.activeSamplingRate)
        vm.toggleRunning()
    }

    @Test
    fun chartWindow_defaultsTo60Seconds_andZoomIsClampedTo6Through600() {
        val vm = createViewModel()
        assertEquals(LuxViewModel.DEFAULT_WINDOW_SECONDS, vm.chartWindowSeconds.value)

        vm.zoomChart(0.1f)
        assertEquals(600, vm.chartWindowSeconds.value)
        vm.zoomChart(0.01f)
        assertEquals(600, vm.chartWindowSeconds.value)

        vm.zoomChart(10f)
        assertEquals(60, vm.chartWindowSeconds.value)

        vm.zoomChart(1.5f)
        assertEquals(40, vm.chartWindowSeconds.value)

        val minimumVm = createViewModel()
        minimumVm.zoomChart(1.5f)
        assertEquals(40, minimumVm.chartWindowSeconds.value)
        minimumVm.zoomChart(10f)
        assertEquals(6, minimumVm.chartWindowSeconds.value)
        minimumVm.zoomChart(10f)
        assertEquals(6, minimumVm.chartWindowSeconds.value)

        listOf(0f, -2f, Float.NaN, Float.POSITIVE_INFINITY).forEach { invalid ->
            minimumVm.zoomChart(invalid)
            assertEquals("invalid zoom $invalid should be ignored", 6, minimumVm.chartWindowSeconds.value)
        }

        minimumVm.zoomChart(0.005f)
        assertEquals(600, minimumVm.chartWindowSeconds.value)
    }

    @Test
    fun statsFollowChartZoom_andAlwaysUseTheVisibleWindow() {
        var now = 910_000L
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor, clock = { now })
        vm.toggleRunning()

        // 10 lux 保持 60 秒（910s..970s），随后 100 lux 保持到 1000s。
        sensor.emit(10f)
        now = 970_000L
        sensor.emit(100f)
        assertEquals(10f, vm.avgLux.value!!, 0f)
        assertEquals(10f, vm.minLux.value!!, 0f)
        assertEquals(100f, vm.maxLux.value!!, 0f)

        now = 1_000_000L
        vm.zoomChart(0.5f)
        assertEquals(120, vm.chartWindowSeconds.value)
        // 120s 窗口：10 占 60s，100 占 30s → (600 + 3000) / 90 = 40。
        assertEquals(40f, vm.avgLux.value!!, 0f)
        assertEquals(10f, vm.minLux.value!!, 0f)
        assertEquals(100f, vm.maxLux.value!!, 0f)
        assertEquals(100f, vm.currentLux.value!!, 0f)

        vm.zoomChart(4f)
        assertEquals(30, vm.chartWindowSeconds.value)
        // 30s 窗口只覆盖 100 lux 保持的时段。
        assertEquals(100f, vm.avgLux.value!!, 0f)
        assertEquals(100f, vm.minLux.value!!, 0f)
        assertEquals(100f, vm.maxLux.value!!, 0f)
        assertEquals(listOf(10f, 100f), vm.history.value.map { it.lux })

        vm.zoomChart(0.1f)
        assertEquals(300, vm.chartWindowSeconds.value)
        assertEquals(40f, vm.avgLux.value!!, 0f)

        vm.resetChartZoom()
        assertEquals(LuxViewModel.DEFAULT_WINDOW_SECONDS, vm.chartWindowSeconds.value)
        // 恢复默认 60s：10 lux 占 30s，100 lux 占 30s → 55。
        assertEquals(55f, vm.avgLux.value!!, 0f)
        assertEquals(10f, vm.minLux.value!!, 0f)
        assertEquals(100f, vm.maxLux.value!!, 0f)
        vm.toggleRunning()
    }

    @Test
    fun resetChartZoom_whenAlreadyDefault_isNoOp() {
        val vm = createViewModel()

        vm.resetChartZoom()

        assertEquals(60, vm.chartWindowSeconds.value)
    }

    @Test
    fun tickerSlidesWindowStatsOverTime_evenWhenThereAreNoNewSamplesOrEvents() {
        var now = 1_000_000L
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor, clock = { now })
        vm.setChartVisible(true)
        vm.toggleRunning()
        dispatcher.scheduler.runCurrent()

        sensor.emit(120f)
        assertEquals(120f, vm.avgLux.value!!, 0f)

        // 30 秒没有新事件，最后一条 120 lux 仍按保持语义计入。
        now = 1_030_000L
        dispatcher.scheduler.advanceTimeBy(16)
        dispatcher.scheduler.runCurrent()
        assertEquals(120f, vm.avgLux.value!!, 0f)

        sensor.emit(0f)
        assertEquals(0f, vm.currentLux.value!!, 0f)
        assertEquals(0f, vm.minLux.value!!, 0f)
        assertEquals(120f, vm.maxLux.value!!, 0f)
        assertEquals(120f, vm.avgLux.value!!, 0f)

        // 再过 40 秒：60s 窗口内 120 lux 只占前 20 秒，0 lux 占后 40 秒。
        now = 1_070_000L
        dispatcher.scheduler.advanceTimeBy(16)
        dispatcher.scheduler.runCurrent()
        assertEquals(1_070_000L, vm.chartTick.value)
        assertEquals(40f, vm.avgLux.value!!, 0f)
        assertEquals(0f, vm.minLux.value!!, 0f)
        assertEquals(120f, vm.maxLux.value!!, 0f)
        vm.toggleRunning()
    }

    @Test
    fun historyIsRetainedForTenMinutes_andOlderSamplesArePrunedWhenANewOneArrives() {
        var now = 1_000_000L
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor, clock = { now })
        vm.toggleRunning()
        sensor.emit(100f)

        now = 1_100_000L
        sensor.emit(200f)
        assertEquals(listOf(100f, 200f), vm.history.value.map { it.lux })

        // 距第一条样本 700 秒：超过 600 秒的历史应被裁剪，恰好 600 秒的保留。
        now = 1_700_000L
        sensor.emit(300f)

        assertEquals(listOf(1_100_000L, 1_700_000L), vm.history.value.map { it.timestamp })
        assertEquals(listOf(200f, 300f), vm.history.value.map { it.lux })
        assertEquals(300f, vm.currentLux.value!!, 0f)
        vm.toggleRunning()
    }

    @Test
    fun stoppedStatsStayFrozenAtStopTime_andZoomStillUsesThatFrozenRange() {
        var now = 950_000L
        val sensor = FakeLightSensor()
        val vm = createViewModel(sensor, clock = { now })
        vm.toggleRunning()
        sensor.emit(100f)
        now = 1_010_000L
        sensor.emit(200f)
        now = 1_020_000L
        vm.toggleRunning()

        assertEquals(MeasurementState.STOPPED, vm.measurementState.value)
        // 默认 60s：100 lux 占 50s，200 lux 占 10s → 7000/60 ≈ 116.667。
        assertEquals(116.667f, vm.avgLux.value!!, 0.01f)

        now = 100_000_000L
        vm.updateCalibration(1f, 0f)
        assertEquals(116.667f, vm.avgLux.value!!, 0.01f)

        vm.zoomChart(2f)
        assertEquals(30, vm.chartWindowSeconds.value)
        // 停止后仍以冻结的 1020s 为窗口末端：100 lux 占 20s，200 lux 占 10s → 133.333。
        assertEquals(133.333f, vm.avgLux.value!!, 0.01f)
        assertEquals(100f, vm.minLux.value!!, 0f)
        assertEquals(200f, vm.maxLux.value!!, 0f)
        assertEquals(200f, vm.currentLux.value!!, 0f)
    }
}
