package com.example

import com.example.alarm.AlarmScheduler
import com.example.data.calendar.AccountProviderBadge
import com.example.data.calendar.MeetingLinks
import com.example.data.calendar.NativeCalendarReader
import com.example.data.calendar.UnifiedScheduleItem
import com.example.ui.components.AiToyActivity
import com.example.ui.components.classifyScheduleEventActivity
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionLogicTest {

    private fun event(title: String, location: String = "", account: String = "me@gmail.com", start: Long = 0L) =
        UnifiedScheduleItem(
            id = title + account + start,
            title = title,
            accountName = account,
            calendarDisplayName = "Cal",
            providerBadge = AccountProviderBadge.GMAIL,
            startTimeMillis = start,
            endTimeMillis = start + 3_600_000L,
            location = location
        )

    @Test
    fun classifier_matchesWholeWordsOnly() {
        assertEquals(AiToyActivity.EATING, classifyScheduleEventActivity(event("Lunch with Sam")))
        assertEquals(AiToyActivity.GYM, classifyScheduleEventActivity(event("Morning run")))
        assertEquals(AiToyActivity.NAPPING, classifyScheduleEventActivity(event("Quick nap")))
        // Substrings that used to trigger the wrong activity:
        assertEquals(AiToyActivity.BUSY_MEETING, classifyScheduleEventActivity(event("Great sync")))
        assertEquals(AiToyActivity.BUSY_MEETING, classifyScheduleEventActivity(event("Quarterly rundown")))
        assertEquals(AiToyActivity.BUSY_MEETING, classifyScheduleEventActivity(event("Snapshot review")))
        assertEquals(AiToyActivity.BUSY_MEETING, classifyScheduleEventActivity(event("Transport planning")))
    }

    @Test
    fun classifier_ignoresAccountName() {
        assertEquals(
            AiToyActivity.BUSY_MEETING,
            classifyScheduleEventActivity(event("Design review", account = "foodie.runner@gmail.com"))
        )
    }

    @Test
    fun meetingLinks_detectsCommonProviders() {
        val meet = MeetingLinks.find("", "Join: https://meet.google.com/abc-defg-hij")
        assertEquals("https://meet.google.com/abc-defg-hij", meet)
        assertEquals("Google Meet", MeetingLinks.platformLabel(meet!!))

        val zoom = MeetingLinks.find("https://us02web.zoom.us/j/123456789?pwd=xyz", null)
        assertTrue(zoom!!.startsWith("https://us02web.zoom.us/j/123456789"))
        assertEquals("Zoom", MeetingLinks.platformLabel(zoom))

        val teams = MeetingLinks.find(null, "<https://teams.microsoft.com/l/meetup-join/19%3ameeting_abc%40thread.v2/0>")
        assertEquals("Teams", MeetingLinks.platformLabel(teams!!))

        assertNull(MeetingLinks.find("Room 4B", "Agenda attached"))
    }

    @Test
    fun deduplicate_mergesSameInviteAcrossAccounts() {
        val a = event("Standup", account = "me@gmail.com", start = 1_000L)
        val b = event("Standup", account = "me@outlook.com", start = 1_000L)
        val c = event("Retro", account = "me@gmail.com", start = 5_000L)
        val merged = NativeCalendarReader.deduplicate(listOf(a, b, c))
        assertEquals(2, merged.size)
        assertEquals(listOf("me@outlook.com"), merged.first { it.title == "Standup" }.alsoInAccounts)
    }

    @Test
    fun alarmScheduler_nextTriggerIsAlwaysInTheFuture() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.OCTOBER, 29, 7, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val later = AlarmScheduler.nextTriggerMillis(8, 0, now)
        assertEquals(30 * 60_000L, later - now)

        // Same minute as "now" must roll over to tomorrow, never fire twice.
        val sameMinute = AlarmScheduler.nextTriggerMillis(7, 30, now)
        assertTrue(sameMinute > now)
        val earlier = AlarmScheduler.nextTriggerMillis(6, 0, now)
        assertTrue(earlier > now)
    }

    @Test
    fun webcamActive_switchesCompanionToBusyOnCallAndLabelsLens() {
        val frontState = com.example.data.hardware.WebcamActivityMonitor.computeState(
            activeIds = setOf("1"),
            facingByCameraId = mapOf("1" to android.hardware.camera2.CameraCharacteristics.LENS_FACING_FRONT)
        )
        assertTrue(frontState.isCameraInUse)
        assertEquals("WEBCAM • FRONT", frontState.activeLensLabel)

        val idleState = com.example.data.hardware.WebcamActivityMonitor.computeState(emptySet())
        org.junit.Assert.assertFalse(idleState.isCameraInUse)

        val afternoonMillis = Calendar.getInstance().apply {
            set(2026, Calendar.OCTOBER, 30, 15, 0, 0)
        }.timeInMillis

        val (activityWhenOnCamera, labelWhenOnCamera) = com.example.ui.components.resolveToyActivity(
            manualOverride = null,
            isAgentThinking = false,
            currentTimeMillis = afternoonMillis,
            schedule = emptyList(),
            isCameraInUse = true
        )
        assertEquals(AiToyActivity.BUSY_MEETING, activityWhenOnCamera)
        assertEquals("ON CALL • WEBCAM", labelWhenOnCamera)

        // Ringing alarm still takes top priority over webcam state
        val (alarmActivity, _) = com.example.ui.components.resolveToyActivity(
            manualOverride = null,
            isAgentThinking = false,
            currentTimeMillis = afternoonMillis,
            schedule = emptyList(),
            chronoState = com.example.ui.components.ActiveChronoHudState(isAlarmRinging = true, ringingAlarmTimeText = "07:00"),
            isCameraInUse = true
        )
        assertEquals(AiToyActivity.ALARM, alarmActivity)
    }

    @Test
    fun idleAutoReturn_afterOneMinute_neverWhileTypingOrDialogOpen() {
        val t0 = 100_000L
        val timeout = com.example.ui.AUTO_RETURN_TIMEOUT_MS
        // Companion page never auto-returns
        org.junit.Assert.assertFalse(
            com.example.ui.shouldAutoReturnToCompanion(0, false, t0 + 5 * timeout, t0)
        )
        for (page in listOf(1, 2, 3)) {
            org.junit.Assert.assertFalse(
                com.example.ui.shouldAutoReturnToCompanion(page, false, t0 + timeout - 100L, t0)
            )
            assertTrue(com.example.ui.shouldAutoReturnToCompanion(page, false, t0 + timeout, t0))
            // An open dialog or the keyboard always blocks the return (no lost text)
            org.junit.Assert.assertFalse(
                com.example.ui.shouldAutoReturnToCompanion(page, true, t0 + 10 * timeout, t0)
            )
            org.junit.Assert.assertFalse(
                com.example.ui.shouldAutoReturnToCompanion(page, false, t0 + 10 * timeout, t0, isKeyboardVisible = true)
            )
        }
        assertEquals(60_000L, timeout)
    }

    @Test
    fun adaptiveBrightness_followsSmoothLogarithmicCurveAndRespectsCeiling() {
        val pitchDark = com.example.ui.computeAdaptiveBrightnessForLux(0f, userScale = 1.0f)
        val dimRoom = com.example.ui.computeAdaptiveBrightnessForLux(15f, userScale = 1.0f)
        val deskLight = com.example.ui.computeAdaptiveBrightnessForLux(200f, userScale = 1.0f)
        val daylight = com.example.ui.computeAdaptiveBrightnessForLux(2000f, userScale = 1.0f)

        assertTrue(pitchDark in 0.03f..0.06f)
        assertTrue(dimRoom > pitchDark)
        assertTrue(deskLight > dimRoom)
        assertTrue(daylight > deskLight)
        assertTrue(daylight <= 1.0f)

        // User scale ceiling limits maximum brightness
        val scaledDaylight = com.example.ui.computeAdaptiveBrightnessForLux(2000f, userScale = 0.5f)
        assertTrue(scaledDaylight <= 0.5f)

        // Exponential moving average smoothing steps gracefully toward target
        val smoothed = com.example.ui.smoothAdaptiveBrightness(
            currentBrightness = 0.10f,
            targetBrightness = 0.90f,
            alpha = 0.25f
        )
        assertEquals(0.30f, smoothed, 0.001f)
    }

    @Test
    fun cameraCutoutBounds_fitsExactLensInAllOrientationsAndDevices() {
        // 1. Top-edge punch-hole where Android's boundingRect starts at top=0 (bezel gap included)
        // Hole diameter is 30px (left=525..555), safeInsetTop is 88px (top=0..88).
        val topAnchoredRect = com.example.ui.components.CutoutBounds(
            left = 525f,
            top = 0f,
            right = 555f,
            bottom = 88f
        )
        val portraitBounds = com.example.ui.components.resolveCameraCutoutBounds(
            windowWidthPx = 1080f,
            windowHeightPx = 2400f,
            displayRotation = android.view.Surface.ROTATION_0,
            hardwareBoundingRects = listOf(topAnchoredRect),
            defaultDiameterPx = 30f,
            defaultCenterInsetPx = 42f
        )
        // Must tighten to a 30x30 circle at the inner tip (top=58..88) instead of a 88px status-bar circle
        assertEquals(30f, portraitBounds.width, 0.01f)
        assertEquals(30f, portraitBounds.height, 0.01f)
        assertEquals(540f, portraitBounds.centerX, 0.01f)
        assertEquals(73f, portraitBounds.centerY, 0.01f)

        // 2. Landscape 90° left-edge punch-hole where boundingRect starts at left=0..88, height=30
        val leftAnchoredRect = com.example.ui.components.CutoutBounds(
            left = 0f,
            top = 525f,
            right = 88f,
            bottom = 555f
        )
        val landscape90Bounds = com.example.ui.components.resolveCameraCutoutBounds(
            windowWidthPx = 2400f,
            windowHeightPx = 1080f,
            displayRotation = android.view.Surface.ROTATION_90,
            hardwareBoundingRects = listOf(leftAnchoredRect),
            defaultDiameterPx = 30f,
            defaultCenterInsetPx = 42f
        )
        assertEquals(30f, landscape90Bounds.width, 0.01f)
        assertEquals(30f, landscape90Bounds.height, 0.01f)
        assertEquals(73f, landscape90Bounds.centerX, 0.01f)
        assertEquals(540f, landscape90Bounds.centerY, 0.01f)

        // 3. Reverse Landscape 270° right-edge punch-hole where boundingRect touches right=2400
        val rightAnchoredRect = com.example.ui.components.CutoutBounds(
            left = 2312f,
            top = 525f,
            right = 2400f,
            bottom = 555f
        )
        val landscape270Bounds = com.example.ui.components.resolveCameraCutoutBounds(
            windowWidthPx = 2400f,
            windowHeightPx = 1080f,
            displayRotation = android.view.Surface.ROTATION_270,
            hardwareBoundingRects = listOf(rightAnchoredRect),
            defaultDiameterPx = 30f,
            defaultCenterInsetPx = 42f
        )
        assertEquals(30f, landscape270Bounds.width, 0.01f)
        assertEquals(30f, landscape270Bounds.height, 0.01f)
        assertEquals(2327f, landscape270Bounds.centerX, 0.01f)
        assertEquals(540f, landscape270Bounds.centerY, 0.01f)

        // 4. Corner punch-hole or detached cutoutPath on another phone is preserved at its exact coordinates
        val cornerPathBounds = com.example.ui.components.CutoutBounds(
            left = 48f,
            top = 36f,
            right = 80f,
            bottom = 68f
        )
        val cornerBounds = com.example.ui.components.resolveCameraCutoutBounds(
            windowWidthPx = 1080f,
            windowHeightPx = 2400f,
            displayRotation = android.view.Surface.ROTATION_0,
            exactPathBounds = cornerPathBounds,
            defaultDiameterPx = 30f,
            defaultCenterInsetPx = 42f
        )
        assertEquals(64f, cornerBounds.centerX, 0.01f)
        assertEquals(52f, cornerBounds.centerY, 0.01f)
        assertEquals(32f, cornerBounds.width, 0.01f)
    }

    @Test
    fun webcamMonitor_ignoresOfflinePhysicalSubSensorsWhenLogicalCameraClosed_andStaysOnWhileLogicalOpen() {
        // When logical camera "0" is available (closed), an inactive physical sub-sensor "0:3"
        // callback on Pixel 6a must NOT cause a false startup flash.
        val closedWithPhysicalNoise = com.example.data.hardware.WebcamActivityMonitor.resolveEffectiveActiveCameraIds(
            activeLogicalIds = emptySet(),
            activePhysicalKeys = setOf("0:3")
        )
        assertTrue(closedWithPhysicalNoise.isEmpty())
        org.junit.Assert.assertFalse(
            com.example.data.hardware.WebcamActivityMonitor.computeState(closedWithPhysicalNoise).isCameraInUse
        )

        // When logical camera "0" or "1" is unavailable (open), it stays continuously active
        // regardless of physical sub-sensor transitions.
        val openLogical = com.example.data.hardware.WebcamActivityMonitor.resolveEffectiveActiveCameraIds(
            activeLogicalIds = setOf("1"),
            activePhysicalKeys = emptySet()
        )
        assertEquals(setOf("1"), openLogical)
        assertTrue(com.example.data.hardware.WebcamActivityMonitor.computeState(openLogical).isCameraInUse)
    }

    @Test
    fun companionWaterBottleFillFraction_scalesAndClampsCleanly() {
        assertEquals(0f, com.example.ui.components.computeWaterBottleFillFraction(0, 8), 0.001f)
        assertEquals(0.375f, com.example.ui.components.computeWaterBottleFillFraction(3, 8), 0.001f)
        assertEquals(1.0f, com.example.ui.components.computeWaterBottleFillFraction(8, 8), 0.001f)
        assertEquals(1.0f, com.example.ui.components.computeWaterBottleFillFraction(11, 8), 0.001f)
        assertEquals(0.6f, com.example.ui.components.computeWaterBottleFillFraction(3, 5), 0.001f)

        // Slosh intensity is 0 when settled and increases smoothly while filling or draining
        assertEquals(0f, com.example.ui.components.computeWaterBottleSloshIntensity(0.5f, 0.5f), 0.001f)
        val oneGlassSlosh = com.example.ui.components.computeWaterBottleSloshIntensity(0.375f, 0.500f)
        assertTrue(oneGlassSlosh in 0.5f..1.0f)

        // Goal graduation ticks reflect the user's daily goal
        val ticksFor6 = com.example.ui.components.computeWaterBottleGoalTicks(6)
        assertEquals(5, ticksFor6.size)
        assertEquals(0.5f, ticksFor6[2], 0.001f)

        // Smooth fill easing curve interpolates monotonically from 0f to 1f
        val e0 = com.example.ui.components.WaterBottleSmoothFillEasing.transform(0f)
        val e25 = com.example.ui.components.WaterBottleSmoothFillEasing.transform(0.25f)
        val e50 = com.example.ui.components.WaterBottleSmoothFillEasing.transform(0.50f)
        val e100 = com.example.ui.components.WaterBottleSmoothFillEasing.transform(1f)
        assertEquals(0f, e0, 0.0001f)
        assertTrue(e25 > e0 && e50 > e25 && e100 >= e50)
        assertEquals(1f, e100, 0.0001f)
    }

    @Test
    fun cameraRingStateMachine_locksAt100PercentWhenActiveAndFadesOutSmoothlyWhenTurnedOff() {
        // 1. Cold start with camera inactive stays OFF at 0% brightness (no startup flash)
        val initialOff = com.example.ui.components.transitionCameraRingState(
            current = com.example.ui.components.CameraRingMachineState(),
            isCameraActive = false,
            fadeOutProgress = 0f
        )
        assertEquals(com.example.ui.components.CameraRingPhase.OFF, initialOff.phase)
        assertEquals(0f, initialOff.brightness, 0.0001f)
        org.junit.Assert.assertFalse(initialOff.isVisible)

        // 2. Turning camera ON immediately locks into ACTIVE_SOLID at 100% brightness (1.0f)
        val activeState = com.example.ui.components.transitionCameraRingState(
            current = initialOff,
            isCameraActive = true,
            fadeOutProgress = 0f
        )
        assertEquals(com.example.ui.components.CameraRingPhase.ACTIVE_SOLID, activeState.phase)
        assertEquals(1.0f, activeState.brightness, 0.0001f)
        assertTrue(activeState.isVisible)

        // Remains at 100% solid brightness continuously while camera stays active
        val stillActiveState = com.example.ui.components.transitionCameraRingState(
            current = activeState,
            isCameraActive = true,
            fadeOutProgress = 0.5f
        )
        assertEquals(com.example.ui.components.CameraRingPhase.ACTIVE_SOLID, stillActiveState.phase)
        assertEquals(1.0f, stillActiveState.brightness, 0.0001f)

        // 3. Turning camera OFF enters FADING_OUT and smoothly decays from 1.0f to 0.0f
        val fade25 = com.example.ui.components.transitionCameraRingState(
            current = activeState,
            isCameraActive = false,
            fadeOutProgress = 0.25f
        )
        assertEquals(com.example.ui.components.CameraRingPhase.FADING_OUT, fade25.phase)
        assertEquals(0.75f, fade25.brightness, 0.0001f)
        assertTrue(fade25.isVisible)

        val fade60 = com.example.ui.components.transitionCameraRingState(
            current = fade25,
            isCameraActive = false,
            fadeOutProgress = 0.60f
        )
        assertEquals(com.example.ui.components.CameraRingPhase.FADING_OUT, fade60.phase)
        assertEquals(0.40f, fade60.brightness, 0.0001f)
        assertTrue(fade60.isVisible)

        // 4. Re-activating the camera mid-fade immediately snaps back to ACTIVE_SOLID at 100% brightness
        val reactivatedMidFade = com.example.ui.components.transitionCameraRingState(
            current = fade60,
            isCameraActive = true,
            fadeOutProgress = 0.60f
        )
        assertEquals(com.example.ui.components.CameraRingPhase.ACTIVE_SOLID, reactivatedMidFade.phase)
        assertEquals(1.0f, reactivatedMidFade.brightness, 0.0001f)

        // 5. Completing fade-out (progress = 1.0f) transitions cleanly to OFF at 0% brightness
        val fadeComplete = com.example.ui.components.transitionCameraRingState(
            current = fade60,
            isCameraActive = false,
            fadeOutProgress = 1.0f
        )
        assertEquals(com.example.ui.components.CameraRingPhase.OFF, fadeComplete.phase)
        assertEquals(0.0f, fadeComplete.brightness, 0.0001f)
        org.junit.Assert.assertFalse(fadeComplete.isVisible)
    }

    @Test
    fun cameraStateViewModel_managesStateFlowTransitionBetweenActiveAndInactive() {
        val viewModel = com.example.ui.CameraStateViewModel.createForTesting()

        // Initially Inactive (0% target brightness)
        assertEquals(com.example.ui.CameraActivityStatus.Inactive, viewModel.activityStatus.value)
        assertEquals(0.0f, viewModel.uiState.value.targetBrightness, 0.0001f)
        assertEquals(com.example.ui.CAMERA_RING_FADEOUT_MIN_STROKE_DP, viewModel.uiState.value.targetStrokeWidthDp, 0.0001f)
        org.junit.Assert.assertFalse(viewModel.isWebcamActive.value)

        // Hardware camera opens -> transitions StateFlow to Active (constant 100% target brightness & 4.5dp stroke)
        val frontCameraTelemetry = com.example.data.hardware.WebcamActivityMonitor.computeState(
            activeIds = setOf("1"),
            facingByCameraId = mapOf("1" to android.hardware.camera2.CameraCharacteristics.LENS_FACING_FRONT)
        )
        viewModel.updateHardwareTelemetryForTest(frontCameraTelemetry)

        assertEquals(com.example.ui.CameraActivityStatus.Active, viewModel.activityStatus.value)
        assertEquals(1.0f, viewModel.uiState.value.targetBrightness, 0.0001f)
        assertEquals(4.5f, viewModel.uiState.value.targetStrokeWidthDp, 0.0001f)
        assertTrue(viewModel.uiState.value.isCameraInUse)
        assertEquals("WEBCAM • FRONT", viewModel.uiState.value.activeLensLabel)
        assertTrue(viewModel.isWebcamActive.value)

        // Hardware camera closes -> transitions StateFlow to Inactive (0% target brightness)
        viewModel.updateHardwareTelemetryForTest(com.example.data.hardware.WebcamTelemetryState())
        assertEquals(com.example.ui.CameraActivityStatus.Inactive, viewModel.activityStatus.value)
        assertEquals(0.0f, viewModel.uiState.value.targetBrightness, 0.0001f)
        org.junit.Assert.assertFalse(viewModel.isWebcamActive.value)

        // Manual preview toggle also transitions StateFlow between Active (100%, 4.5dp) and Inactive (0%)
        viewModel.toggleWebcamPreview()
        assertEquals(com.example.ui.CameraActivityStatus.Active, viewModel.activityStatus.value)
        assertEquals(1.0f, viewModel.uiState.value.targetBrightness, 0.0001f)
        assertEquals(4.5f, viewModel.uiState.value.targetStrokeWidthDp, 0.0001f)
        assertTrue(viewModel.uiState.value.isPreviewOnly)

        viewModel.stopWebcamPreview()
        assertEquals(com.example.ui.CameraActivityStatus.Inactive, viewModel.activityStatus.value)
        assertEquals(0.0f, viewModel.uiState.value.targetBrightness, 0.0001f)

        // Verify CameraRingSlowFadeOutEasing curve eases smoothly and monotonically from 0f to 1f
        val ease0 = com.example.ui.CameraRingSlowFadeOutEasing.transform(0.0f)
        val ease25 = com.example.ui.CameraRingSlowFadeOutEasing.transform(0.25f)
        val ease50 = com.example.ui.CameraRingSlowFadeOutEasing.transform(0.50f)
        val ease75 = com.example.ui.CameraRingSlowFadeOutEasing.transform(0.75f)
        val ease100 = com.example.ui.CameraRingSlowFadeOutEasing.transform(1.0f)
        assertEquals(0.0f, ease0, 0.0001f)
        assertTrue(ease25 in 0.01f..0.99f && ease25 > ease0)
        assertTrue(ease50 > ease25)
        assertTrue(ease75 > ease50)
        assertEquals(1.0f, ease100, 0.0001f)
    }

    @Test
    fun batteryTelemetry_estimatesTimeUntilFullAndEmpty() {
        val chargingTelemetry = com.example.data.hardware.BatteryTelemetry(
            levelPercent = 68,
            isCharging = true,
            voltageMv = 4280,
            currentMa = 2200,
            powerSource = "USB-PD"
        )
        assertTrue(chargingTelemetry.resolvedEstimatedMinutes > 0)
        assertTrue(chargingTelemetry.etaStatusLabel.contains("UNTIL FULL"))
        assertTrue(chargingTelemetry.compactEtaBadge.contains("to full"))

        val dischargingTelemetry = com.example.data.hardware.BatteryTelemetry(
            levelPercent = 75,
            isCharging = false,
            voltageMv = 3950,
            currentMa = 450,
            powerSource = "BATTERY"
        )
        assertTrue(dischargingTelemetry.resolvedEstimatedMinutes > 0)
        assertTrue(dischargingTelemetry.etaStatusLabel.contains("UNTIL EMPTY"))
        assertTrue(dischargingTelemetry.compactEtaBadge.contains("left"))

        val fullTelemetry = com.example.data.hardware.BatteryTelemetry(
            levelPercent = 100,
            isCharging = true,
            powerSource = "USB-PD"
        )
        assertEquals(0, fullTelemetry.resolvedEstimatedMinutes)
        assertEquals("FULL • 100% CHARGED", fullTelemetry.etaStatusLabel)
        assertEquals("FULL", fullTelemetry.compactEtaBadge)

        val osEstimateMin = com.example.data.hardware.BatteryTelemetryMonitor.estimateMinutesUntilFullOrEmpty(
            levelPercent = 50,
            isCharging = true,
            currentMa = 1800,
            osChargeTimeRemainingMs = 42 * 60_000L
        )
        assertEquals(42, osEstimateMin)
    }

    @Test
    fun companionFestivalOutfit_detectsFestivalsDatesCalendarAndOverrides() {
        val diwaliNow = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 8, 12, 0, 0)
        }.timeInMillis
        assertEquals(
            "DIWALI",
            com.example.wellness.WellnessEngine.companionHat(emptyList(), diwaliNow, enabled = true, manualOverride = "AUTO")
        )

        val christmasNow = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 25, 10, 0, 0)
        }.timeInMillis
        assertEquals(
            "SANTA",
            com.example.wellness.WellnessEngine.companionHat(emptyList(), christmasNow, enabled = true, manualOverride = "AUTO")
        )

        val halloweenNow = Calendar.getInstance().apply {
            set(2026, Calendar.OCTOBER, 31, 18, 0, 0)
        }.timeInMillis
        assertEquals(
            "WITCH",
            com.example.wellness.WellnessEngine.companionHat(emptyList(), halloweenNow, enabled = true, manualOverride = "AUTO")
        )

        val holiNow = Calendar.getInstance().apply {
            set(2026, Calendar.MARCH, 4, 14, 0, 0)
        }.timeInMillis
        assertEquals(
            "HOLI",
            com.example.wellness.WellnessEngine.companionHat(emptyList(), holiNow, enabled = true, manualOverride = "AUTO")
        )

        val regularDay = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 12, 12, 0, 0)
        }.timeInMillis
        val eidEvent = listOf(event("Eid Dinner with Family", start = regularDay + 60_000L))
        assertEquals(
            "EID",
            com.example.wellness.WellnessEngine.companionHat(eidEvent, regularDay, enabled = true, manualOverride = "AUTO")
        )

        assertEquals(
            "LUNAR_NEW_YEAR",
            com.example.wellness.WellnessEngine.companionHat(emptyList(), regularDay, enabled = true, manualOverride = "LUNAR_NEW_YEAR")
        )
        assertNull(
            com.example.wellness.WellnessEngine.companionHat(emptyList(), diwaliNow, enabled = true, manualOverride = "NONE")
        )

        // Verify resolveHolidayOutfit metadata for calendar-triggered Christmas and Halloween events
        val christmasInvite = UnifiedScheduleItem(
            id = "xmas_party",
            title = "Office Christmas Party",
            accountName = "me@gmail.com",
            calendarDisplayName = "Holidays in United States",
            providerBadge = AccountProviderBadge.GMAIL,
            startTimeMillis = regularDay,
            endTimeMillis = regularDay + 3_600_000L,
            location = "Main Hall",
            isAllDay = true
        )
        val xmasResolution = com.example.wellness.WellnessEngine.resolveHolidayOutfit(
            schedule = listOf(christmasInvite),
            now = regularDay,
            enabled = true,
            manualOverride = "AUTO"
        )
        assertEquals(com.example.wellness.FestivalOutfit.SANTA, xmasResolution?.outfit)
        assertEquals(com.example.wellness.HolidayDetectionSource.CALENDAR_EVENT, xmasResolution?.source)
        assertEquals("Office Christmas Party", xmasResolution?.holidayTitle)
        assertEquals("Holidays in United States", xmasResolution?.calendarName)

        // Spooky Halloween calendar event on a regular day
        val spookyEvent = event("Spooky Halloween Costume Night", start = regularDay + 120_000L)
        val halloweenResolution = com.example.wellness.WellnessEngine.resolveHolidayOutfit(
            schedule = listOf(spookyEvent),
            now = regularDay,
            enabled = true,
            manualOverride = "AUTO"
        )
        assertEquals(com.example.wellness.FestivalOutfit.WITCH, halloweenResolution?.outfit)
        assertEquals(com.example.wellness.HolidayDetectionSource.CALENDAR_EVENT, halloweenResolution?.source)

        // Generic public holiday from a synced "Holidays" calendar falls back to festive PARTY outfit
        val publicHoliday = UnifiedScheduleItem(
            id = "pub_hol",
            title = "Summer Bank Holiday",
            accountName = "me@gmail.com",
            calendarDisplayName = "Public Holidays",
            providerBadge = AccountProviderBadge.GMAIL,
            startTimeMillis = regularDay,
            endTimeMillis = regularDay + 86_400_000L,
            location = "",
            isAllDay = true
        )
        val publicHolidayRes = com.example.wellness.WellnessEngine.resolveHolidayOutfit(
            schedule = listOf(publicHoliday),
            now = regularDay,
            enabled = true,
            manualOverride = "AUTO"
        )
        assertEquals(com.example.wellness.FestivalOutfit.PARTY, publicHolidayRes?.outfit)
        assertEquals("Summer Bank Holiday", publicHolidayRes?.holidayTitle)

        // Day after Diwali (Nov 9, 2026) and day before Diwali (Nov 7, 2026) must NOT show Diwali outfit
        val dayAfterDiwali = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 9, 9, 0, 0)
        }.timeInMillis
        val dayBeforeDiwali = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 7, 18, 0, 0)
        }.timeInMillis
        assertNull(
            com.example.wellness.WellnessEngine.companionHat(emptyList(), dayAfterDiwali, enabled = true, manualOverride = "AUTO")
        )
        assertNull(
            com.example.wellness.WellnessEngine.companionHat(emptyList(), dayBeforeDiwali, enabled = true, manualOverride = "AUTO")
        )

        // Day after Christmas (Dec 26, 2026) and day after Halloween (Nov 1, 2026) must NOT show holiday outfit
        val dec26 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 26, 10, 0, 0)
        }.timeInMillis
        val nov1 = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 1, 10, 0, 0)
        }.timeInMillis
        assertNull(
            com.example.wellness.WellnessEngine.companionHat(emptyList(), dec26, enabled = true, manualOverride = "AUTO")
        )
        assertNull(
            com.example.wellness.WellnessEngine.companionHat(emptyList(), nov1, enabled = true, manualOverride = "AUTO")
        )

        // Ended calendar event on the same day or previous day must NOT keep the holiday outfit active
        val endedDiwaliEvent = event("Diwali Puja", start = regularDay - 7_200_000L) // ended 1 hour ago
        assertNull(
            com.example.wellness.WellnessEngine.companionHat(listOf(endedDiwaliEvent), regularDay, enabled = true, manualOverride = "AUTO")
        )

        // Manual festival outfit preview selected on Nov 8 automatically expires back to AUTO on Nov 9
        val settingsOnNov8 = com.example.data.preferences.DockSettings(
            companionFestivalOutfit = "DIWALI",
            companionFestivalOutfitSetDay = "2026-11-08"
        )
        assertEquals("DIWALI", settingsOnNov8.effectiveFestivalOutfitOverride(diwaliNow))
        assertEquals("AUTO", settingsOnNov8.effectiveFestivalOutfitOverride(dayAfterDiwali))

        // Verify precise HolidayPeriod start and end timestamps and immediate reversion at endMillis
        val periods2026 = com.example.wellness.WellnessEngine.holidayPeriodsForYear(2026)
        val diwaliPeriod = periods2026.first { it.outfit == com.example.wellness.FestivalOutfit.DIWALI }
        assertEquals(Calendar.NOVEMBER, diwaliPeriod.startMonth)
        assertEquals(8, diwaliPeriod.startDay)
        assertEquals(Calendar.NOVEMBER, diwaliPeriod.endMonth)
        assertEquals(8, diwaliPeriod.endDay)

        // 1ms before Diwali starts -> null (default appearance)
        assertNull(
            com.example.wellness.WellnessEngine.resolveHolidayOutfit(emptyList(), diwaliPeriod.startMillis - 1L, enabled = true)
        )
        // Exact start of Diwali (00:00:00.000 Nov 8, 2026) -> DIWALI with exact bounds
        val atDiwaliStart = com.example.wellness.WellnessEngine.resolveHolidayOutfit(emptyList(), diwaliPeriod.startMillis, enabled = true)
        assertEquals(com.example.wellness.FestivalOutfit.DIWALI, atDiwaliStart?.outfit)
        assertEquals(diwaliPeriod.startMillis, atDiwaliStart?.startMillis)
        assertEquals(diwaliPeriod.endMillis, atDiwaliStart?.endMillis)
        assertTrue(atDiwaliStart!!.isActiveAt(diwaliPeriod.endMillis - 1L))
        // Exact end of Diwali (00:00:00.000 Nov 9, 2026) -> immediately reverts to null (default appearance)
        assertTrue(atDiwaliStart.hasExpiredAt(diwaliPeriod.endMillis))
        assertNull(
            com.example.wellness.WellnessEngine.resolveHolidayOutfit(emptyList(), diwaliPeriod.endMillis, enabled = true)
        )

        // Multi-day Christmas period (Dec 24 00:00 -> Dec 26 00:00 exclusive)
        val christmasPeriod = periods2026.first { it.outfit == com.example.wellness.FestivalOutfit.SANTA }
        assertEquals(24, christmasPeriod.startDay)
        assertEquals(25, christmasPeriod.endDay)
        assertTrue(christmasPeriod.isActiveAt(christmasPeriod.startMillis))
        assertTrue(christmasPeriod.isActiveAt(christmasPeriod.endMillis - 1L))
        assertTrue(christmasPeriod.hasEndedAt(christmasPeriod.endMillis))
        assertNull(
            com.example.wellness.WellnessEngine.resolveHolidayOutfit(emptyList(), christmasPeriod.endMillis, enabled = true)
        )
    }

    @Test
    fun dailyHabitGoals_tracksCompletionCountersAndPersistsInSettings() {
        val readHabit = com.example.wellness.DailyHabitGoal(
            id = com.example.wellness.DailyHabitGoal.slugIdForTitle("Read 15 minutes"),
            title = "Read 15 minutes",
            emoji = "📖",
            targetCount = 1
        )
        val stretchHabit = com.example.wellness.DailyHabitGoal(
            id = "stretch",
            title = "Stretch",
            emoji = "🧘",
            targetCount = 2
        )
        assertEquals("read_15_minutes", readHabit.id)
        assertEquals("HABIT:read_15_minutes", readHabit.logType)

        // Verify round-trip encoding/decoding of custom daily habits
        val encoded = com.example.wellness.DailyHabitGoal.encodeList(listOf(readHabit, stretchHabit))
        val restored = com.example.wellness.DailyHabitGoal.decodeList(encoded)
        assertEquals(2, restored.size)
        assertEquals(readHabit, restored[0])
        assertEquals(stretchHabit, restored[1])

        // Verify completion counter aggregation in WellnessRepository.computeStats
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 9, 14, 0, 0)
        }.timeInMillis
        val todayKey = com.example.wellness.WellnessDay.key(now)
        val yesterdayKey = com.example.wellness.WellnessDay.key(now - 24 * 3_600_000L)

        val logs = listOf(
            com.example.data.local.WellnessLogEntity(type = readHabit.logType, atMillis = now - 60_000L, dayKey = todayKey),
            com.example.data.local.WellnessLogEntity(type = stretchHabit.logType, atMillis = now - 30_000L, dayKey = todayKey),
            com.example.data.local.WellnessLogEntity(type = stretchHabit.logType, atMillis = now - 24 * 3_600_000L, dayKey = yesterdayKey)
        )

        val stats = com.example.wellness.WellnessRepository.computeStats(
            logs = logs,
            priorities = emptyList(),
            waterGoal = 8,
            dailyHabits = listOf(readHabit, stretchHabit),
            now = now
        )
        assertEquals(1, stats.countForHabit(readHabit.id))
        assertTrue(stats.isHabitGoalMet(readHabit))
        assertEquals(1, stats.countForHabit(stretchHabit.id))
        org.junit.Assert.assertFalse(stats.isHabitGoalMet(stretchHabit))
        assertEquals(1, stats.habitsGoalMetToday)
        assertEquals(2, stats.habitsTotalGoals)
        assertEquals(2, stats.habitCompletionsToday)
        assertEquals(3, stats.habitCompletionsWeek)
        assertEquals(7, stats.last7DaysHabitStatus.size)
        assertTrue(stats.last7DaysHabitStatus.last().isToday)
        assertEquals(1, stats.last7DaysHabitStatus.last().goalsMet)

        // Verify consecutive-day streak calculation when all habit goals are met across 3 consecutive days
        val twoDaysAgoKey = com.example.wellness.WellnessDay.key(now - 2L * 24 * 3_600_000L)
        val streakLogs = mutableListOf<com.example.data.local.WellnessLogEntity>()
        for (dayKey in listOf(twoDaysAgoKey, yesterdayKey, todayKey)) {
            streakLogs += com.example.data.local.WellnessLogEntity(type = readHabit.logType, atMillis = now, dayKey = dayKey)
            repeat(2) {
                streakLogs += com.example.data.local.WellnessLogEntity(type = stretchHabit.logType, atMillis = now, dayKey = dayKey)
            }
        }
        val streakStats = com.example.wellness.WellnessRepository.computeStats(
            logs = streakLogs,
            priorities = emptyList(),
            waterGoal = 8,
            dailyHabits = listOf(readHabit, stretchHabit),
            now = now
        )
        assertEquals(3, streakStats.habitStreakDays)
        assertEquals(3, streakStats.streakForHabit(readHabit.id))
        assertEquals(3, streakStats.streakForHabit(stretchHabit.id))
        assertEquals(3, streakStats.last7DaysHabitStatus.count { it.allGoalsMet })
        assertTrue(streakStats.last7DaysHabitStatus.last().allGoalsMet)

        // Verify celebratory confetti/particle burst trigger when habit goal is met or streak increases
        assertTrue(
            com.example.ui.shouldTriggerHabitCelebrationBurst(
                previousGoalsMet = 1,
                currentGoalsMet = 2,
                previousStreakDays = 2,
                currentStreakDays = 3
            )
        )
        assertTrue(
            com.example.ui.shouldTriggerHabitCelebrationBurst(
                previousGoalsMet = 0,
                currentGoalsMet = 1,
                previousStreakDays = 0,
                currentStreakDays = 0
            )
        )
        org.junit.Assert.assertFalse(
            com.example.ui.shouldTriggerHabitCelebrationBurst(
                previousGoalsMet = 1,
                currentGoalsMet = 1,
                previousStreakDays = 2,
                currentStreakDays = 2
            )
        )
        org.junit.Assert.assertFalse(
            com.example.ui.shouldTriggerHabitCelebrationBurst(
                previousGoalsMet = 2,
                currentGoalsMet = 1,
                previousStreakDays = 3,
                currentStreakDays = 2
            )
        )

        val particles = com.example.ui.generateHabitCelebrationParticles(burstSeed = 1, particleCount = 28)
        assertEquals(28, particles.size)
        assertTrue(particles.any { it.isRibbon } && particles.any { !it.isRibbon })

        val (_, _, alphaMid) = com.example.ui.computeHabitParticlePosition(particles.first(), progress = 0.35f, maxRadiusPx = 200f)
        val (_, _, alphaEnd) = com.example.ui.computeHabitParticlePosition(particles.first(), progress = 1.0f, maxRadiusPx = 200f)
        assertEquals(1.0f, alphaMid, 0.001f)
        assertEquals(0.0f, alphaEnd, 0.001f)

        // Verify current-month calendar-style grid view model & week row layout (November 2026: 30 days, Nov 1 = Sunday -> 0 leading empty cells)
        val monthCal = streakStats.currentMonthHabitCalendar
        org.junit.Assert.assertNotNull(monthCal)
        assertEquals(2026, monthCal!!.year)
        assertEquals(Calendar.NOVEMBER, monthCal.monthZeroBased)
        assertEquals("November 2026", monthCal.monthTitle)
        assertEquals(0, monthCal.leadingEmptyCells)
        assertEquals(30, monthCal.daysInMonth)
        assertEquals(30, monthCal.days.size)
        assertEquals(3, monthCal.perfectDaysCount)
        assertEquals(3, monthCal.activeDaysCount)
        assertEquals(9, monthCal.elapsedDaysCount) // Nov 1..Nov 9 elapsed

        val nov9Cell = monthCal.days[8] // 1-indexed day 9
        assertEquals(9, nov9Cell.dayOfMonth)
        assertTrue(nov9Cell.isToday)
        org.junit.Assert.assertFalse(nov9Cell.isFuture)
        assertTrue(nov9Cell.allGoalsMet)
        assertEquals(2, nov9Cell.goalsMet)
        assertEquals(listOf("📖", "🧘"), nov9Cell.completedHabitEmojis)

        val nov10Cell = monthCal.days[9] // 1-indexed day 10 (future)
        assertEquals(10, nov10Cell.dayOfMonth)
        assertTrue(nov10Cell.isFuture)
        org.junit.Assert.assertFalse(nov10Cell.allGoalsMet)

        val gridRows = com.example.ui.buildHabitMonthGridRows(monthCal)
        assertEquals(5, gridRows.size) // 30 days starting on Sunday -> 5 rows of 7
        assertTrue(gridRows.all { it.size == 7 })
        assertEquals(1, gridRows.first().first()?.dayOfMonth)
        assertEquals(30, gridRows.last()[1]?.dayOfMonth)
        assertNull(gridRows.last()[2]) // trailing empty cell after Nov 30
    }

    @Test
    fun calendarAutoRefresh_detectsChangedRescheduledAndCancelledMeetings() {
        val now = 1_762_700_000_000L
        val standup = UnifiedScheduleItem(
            id = "sys_101_${now + 15 * 60_000L}",
            title = "Daily Standup",
            accountName = "dev@gmail.com",
            calendarDisplayName = "Work",
            providerBadge = AccountProviderBadge.GMAIL,
            startTimeMillis = now + 15 * 60_000L,
            endTimeMillis = now + 45 * 60_000L,
            location = "Google Meet",
            joinUrl = "https://meet.google.com/abc-defg-hij",
            sourceEventId = 101L
        )
        val designReview = UnifiedScheduleItem(
            id = "sys_202_${now + 60 * 60_000L}",
            title = "Design Review",
            accountName = "dev@gmail.com",
            calendarDisplayName = "Work",
            providerBadge = AccountProviderBadge.GMAIL,
            startTimeMillis = now + 60 * 60_000L,
            endTimeMillis = now + 90 * 60_000L,
            location = "Room 3B",
            sourceEventId = 202L
        )
        val sprintPlanning = UnifiedScheduleItem(
            id = "sys_303_${now + 120 * 60_000L}",
            title = "Sprint Planning",
            accountName = "dev@gmail.com",
            calendarDisplayName = "Work",
            providerBadge = AccountProviderBadge.GMAIL,
            startTimeMillis = now + 120 * 60_000L,
            endTimeMillis = now + 180 * 60_000L,
            location = "Room 1A",
            sourceEventId = 303L
        )

        val previousSnapshot = listOf(standup, designReview, sprintPlanning)

        // 1. Reschedule Design Review (+30m, new instance ID but same sourceEventId 202L),
        //    update Sprint Planning location/title, and cancel Daily Standup.
        val rescheduledDesignReview = designReview.copy(
            id = "sys_202_${now + 90 * 60_000L}",
            startTimeMillis = now + 90 * 60_000L,
            endTimeMillis = now + 120 * 60_000L
        )
        val updatedSprintPlanning = sprintPlanning.copy(
            title = "Sprint Planning (Q4)",
            location = "Zoom Link"
        )
        val currentSnapshot = listOf(rescheduledDesignReview, updatedSprintPlanning)

        val diff = com.example.data.calendar.NativeCalendarReader.computeScheduleDiff(
            previous = previousSnapshot,
            current = currentSnapshot,
            nowMillis = now
        )
        assertTrue(diff.hasChanges)
        assertTrue(diff.hasModifiedOrCancelledMeetings)
        assertEquals(1, diff.rescheduled.size)
        assertEquals(202L, diff.rescheduled.first().updated.sourceEventId)
        assertEquals(now + 90 * 60_000L, diff.rescheduled.first().updated.startTimeMillis)

        assertEquals(1, diff.updated.size)
        assertEquals("Sprint Planning (Q4)", diff.updated.first().updated.title)

        assertEquals(1, diff.cancelled.size)
        assertEquals("Daily Standup", diff.cancelled.first().title)
        assertTrue(diff.formatBannerSummary(use24Hour = true)!!.contains("Cancelled: Daily Standup"))

        // 2. Verify cancelled title prefix detection & automatic filtering in deduplicate and planAlerts
        assertTrue(com.example.data.calendar.NativeCalendarReader.isCancelledEventTitle("Canceled: Daily Standup"))
        assertTrue(com.example.data.calendar.NativeCalendarReader.isCancelledEventTitle("Cancelled: Sync"))
        assertTrue(com.example.data.calendar.NativeCalendarReader.isCancelledEventTitle("[Cancelled] Architecture Review"))
        org.junit.Assert.assertFalse(com.example.data.calendar.NativeCalendarReader.isCancelledEventTitle("Design Review"))

        val cancelledInviteCopy = standup.copy(title = "Canceled: Daily Standup")
        val deduped = com.example.data.calendar.NativeCalendarReader.deduplicate(
            listOf(cancelledInviteCopy, rescheduledDesignReview)
        )
        assertEquals(1, deduped.size)
        assertEquals("Design Review", deduped.first().title)

        val plannedAlerts = com.example.alarm.MeetingAlertScheduler.planAlerts(
            events = listOf(cancelledInviteCopy, rescheduledDesignReview),
            leadMinutes = 10,
            now = now
        )
        assertEquals(1, plannedAlerts.size)
        assertEquals(rescheduledDesignReview.id, plannedAlerts.first().first.id)
        assertEquals(rescheduledDesignReview.startTimeMillis - 10 * 60_000L, plannedAlerts.first().second)
    }

    @Test
    fun solarThemeSchedule_automaticallyTogglesLightAndDarkBetweenSunriseAndSunset() {
        val tz = java.util.TimeZone.getTimeZone("Europe/Paris")
        val settings = com.example.data.preferences.DockSettings(
            autoSolarThemeEnabled = true,
            themeMode = "AUTO_SOLAR",
            cityLat = 46.5802,
            cityLon = 0.3404,
            autoDimInDark = true
        )

        fun timeAt(hour: Int, minute: Int): Long {
            return Calendar.getInstance(tz).apply {
                set(2026, Calendar.MAY, 15, hour, minute, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        val sunriseOverride = 6 * 60 + 30 // 06:30
        val sunsetOverride = 20 * 60 + 45 // 20:45

        // 1. Before sunrise (05:45) -> Dark theme
        org.junit.Assert.assertFalse(
            settings.isLightThemeActive(
                currentTimeMillis = timeAt(5, 45),
                sunriseOverride = sunriseOverride,
                sunsetOverride = sunsetOverride,
                ambientLux = 80f,
                timeZone = tz
            )
        )

        // 2. Exactly at sunrise (06:30) and midday (13:00) -> Light theme
        assertTrue(
            settings.isLightThemeActive(
                currentTimeMillis = timeAt(6, 30),
                sunriseOverride = sunriseOverride,
                sunsetOverride = sunsetOverride,
                ambientLux = 150f,
                timeZone = tz
            )
        )
        assertTrue(
            settings.isLightThemeActive(
                currentTimeMillis = timeAt(13, 0),
                sunriseOverride = sunriseOverride,
                sunsetOverride = sunsetOverride,
                ambientLux = 300f,
                timeZone = tz
            )
        )

        // 3. Pitch-dark room during daytime (< 4 lux) with autoDimInDark -> matches dark room lighting
        org.junit.Assert.assertFalse(
            settings.isLightThemeActive(
                currentTimeMillis = timeAt(13, 0),
                sunriseOverride = sunriseOverride,
                sunsetOverride = sunsetOverride,
                ambientLux = 1.5f,
                timeZone = tz
            )
        )

        // 4. At sunset (20:45) and late night (23:15) -> Dark theme
        org.junit.Assert.assertFalse(
            settings.isLightThemeActive(
                currentTimeMillis = timeAt(20, 45),
                sunriseOverride = sunriseOverride,
                sunsetOverride = sunsetOverride,
                ambientLux = 120f,
                timeZone = tz
            )
        )
        org.junit.Assert.assertFalse(
            settings.isLightThemeActive(
                currentTimeMillis = timeAt(23, 15),
                sunriseOverride = sunriseOverride,
                sunsetOverride = sunsetOverride,
                ambientLux = 120f,
                timeZone = tz
            )
        )

        // 5. Manual Light override forces Light theme even at night (unless nightRedMode is on)
        val manualLight = settings.copy(autoSolarThemeEnabled = false, themeMode = "LIGHT")
        assertTrue(
            manualLight.isLightThemeActive(
                currentTimeMillis = timeAt(23, 15),
                sunriseOverride = sunriseOverride,
                sunsetOverride = sunsetOverride,
                ambientLux = 10f,
                timeZone = tz
            )
        )

        // 6. Manual Dark override forces Dark theme even at midday
        val manualDark = settings.copy(autoSolarThemeEnabled = false, themeMode = "DARK")
        org.junit.Assert.assertFalse(
            manualDark.isLightThemeActive(
                currentTimeMillis = timeAt(13, 0),
                sunriseOverride = sunriseOverride,
                sunsetOverride = sunsetOverride,
                ambientLux = 500f,
                timeZone = tz
            )
        )
    }

    @Test
    fun fitbitHeartRateAnalytics_zonesDownsamplingAndSourceMapping() {
        // Zone classification with resting HR = 58 -> resting upper = 66
        assertEquals(
            com.example.data.health.HeartRateZone.RESTING,
            com.example.data.health.HeartRateAnalytics.classifyZone(64, restingBpm = 58)
        )
        assertEquals(
            com.example.data.health.HeartRateZone.LIGHT,
            com.example.data.health.HeartRateAnalytics.classifyZone(82, restingBpm = 58)
        )
        assertEquals(
            com.example.data.health.HeartRateZone.FAT_BURN,
            com.example.data.health.HeartRateAnalytics.classifyZone(108, restingBpm = 58)
        )
        assertEquals(
            com.example.data.health.HeartRateZone.CARDIO,
            com.example.data.health.HeartRateAnalytics.classifyZone(132, restingBpm = 58)
        )
        assertEquals(
            com.example.data.health.HeartRateZone.PEAK,
            com.example.data.health.HeartRateAnalytics.classifyZone(158, restingBpm = 58)
        )

        // Downsampling dense intraday stream preserves chronological endpoints
        val densePoints = (0 until 120).map { i ->
            com.example.data.health.HeartRateSamplePoint(
                timestampMillis = 1_700_000_000_000L + i * 60_000L,
                bpm = 62 + (i % 25)
            )
        }
        val sampled = com.example.data.health.HeartRateAnalytics.downsampleIntradayPoints(
            points = densePoints.shuffled(),
            maxPoints = 36
        )
        assertEquals(36, sampled.size)
        assertEquals(densePoints.first(), sampled.first())
        assertEquals(densePoints.last(), sampled.last())
        assertTrue(sampled.zipWithNext().all { (a, b) -> a.timestampMillis <= b.timestampMillis })

        // Source package attribution
        assertEquals("Fitbit", com.example.data.health.HeartRateAnalytics.friendlySourceName("com.fitbit.FitbitMobile"))
        assertEquals("Google Fit", com.example.data.health.HeartRateAnalytics.friendlySourceName("com.google.android.apps.fitness"))
        assertEquals("Wear OS", com.example.data.health.HeartRateAnalytics.friendlySourceName("com.google.android.wearable.app"))

        // Relative age & clamped pulse period
        assertEquals("Just now", com.example.data.health.HeartRateAnalytics.formatRelativeSampleAge(100_000L, 120_000L))
        assertEquals("5m ago", com.example.data.health.HeartRateAnalytics.formatRelativeSampleAge(100_000L, 400_000L))
        assertEquals("2h ago", com.example.data.health.HeartRateAnalytics.formatRelativeSampleAge(0L, 2 * 3_600_000L))
        assertTrue(com.example.data.health.HeartRateAnalytics.pulsePeriodMs(75) in 500..1300)

        val connectedState = com.example.data.health.FitbitBpmUiState(
            status = com.example.data.health.HeartRateConnectionStatus.CONNECTED,
            latestBpm = 72,
            restingBpm = 58,
            minBpmToday = 55,
            maxBpmToday = 114,
            avgBpmToday = 74
        )
        assertEquals(com.example.data.health.HeartRateZone.LIGHT, connectedState.zone)
        assertTrue(connectedState.hasAnyBpmReading)
    }
}







