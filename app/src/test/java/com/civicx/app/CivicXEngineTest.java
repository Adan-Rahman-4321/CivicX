package com.civicx.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.civicx.app.backend.GeoUtils;
import com.civicx.app.backend.VerificationRewardEngine;
import com.civicx.app.model.User;
import com.civicx.app.model.VerificationOutcome;

import org.junit.Test;

public class CivicXEngineTest {

    private VerificationRewardEngine.RuleInput baseValidInput() {
        VerificationRewardEngine.RuleInput in = new VerificationRewardEngine.RuleInput();
        in.accountStatus = "ACTIVE";
        in.binFoundAndActive = true;
        in.distanceMeters = 4.2;
        in.allowedRadiusMeters = 15.0;
        in.secondsSinceLastBinSubmission = Long.MAX_VALUE;
        in.cooldownMinutes = 15;
        in.actionsUsedToday = 4;
        in.dailyCap = 10;
        in.actionsInLastHour = 1;
        in.locationSpoofSuspected = false;
        return in;
    }

    @Test
    public void haversineDistance_computesCloseAndFarCorrectly() {
        double same = GeoUtils.haversineMeters(37.77494, -122.41940, 37.77494, -122.41940);
        assertEquals(0.0, same, 0.01);

        double near = GeoUtils.haversineMeters(37.77494, -122.41940, 37.77498, -122.41940);
        assertTrue(near > 3.0 && near < 6.0);

        double far = GeoUtils.haversineMeters(37.77494, -122.41940, 37.77620, -122.41940);
        assertTrue(far > 130.0);
    }

    @Test
    public void tierThresholds_matchFrdRules() {
        assertEquals("Bronze", User.computeTier(999));
        assertEquals("Silver", User.computeTier(1000));
        assertEquals("Gold", User.computeTier(5000));
        assertEquals("Diamond", User.computeTier(20000));
    }

    @Test
    public void verification_approvesValidDeposit() {
        VerificationRewardEngine.RuleEvaluation res =
                VerificationRewardEngine.evaluateRules(baseValidInput());
        assertEquals(VerificationOutcome.Status.APPROVED, res.status);
    }

    @Test
    public void verification_rejectsOutsideProximity() {
        VerificationRewardEngine.RuleInput in = baseValidInput();
        in.distanceMeters = 42.0;
        VerificationRewardEngine.RuleEvaluation res = VerificationRewardEngine.evaluateRules(in);
        assertEquals(VerificationOutcome.Status.REJECTED_PROXIMITY, res.status);
    }

    @Test
    public void verification_flagsLargeGpsDrift() {
        VerificationRewardEngine.RuleInput in = baseValidInput();
        in.distanceMeters = 140.0;
        VerificationRewardEngine.RuleEvaluation res = VerificationRewardEngine.evaluateRules(in);
        assertEquals(VerificationOutcome.Status.FLAGGED_FOR_REVIEW, res.status);
        assertTrue(res.fraudScore >= 50);
    }

    @Test
    public void verification_rejectsCooldownAndFlagsRapidRepeat() {
        VerificationRewardEngine.RuleInput cooldownIn = baseValidInput();
        cooldownIn.secondsSinceLastBinSubmission = 480; // 8m ago
        VerificationRewardEngine.RuleEvaluation cooldownRes = VerificationRewardEngine.evaluateRules(cooldownIn);
        assertEquals(VerificationOutcome.Status.REJECTED_COOLDOWN, cooldownRes.status);
        assertEquals(7L, cooldownRes.cooldownRemainingMinutes);

        VerificationRewardEngine.RuleInput rapidIn = baseValidInput();
        rapidIn.secondsSinceLastBinSubmission = 120; // 2m ago
        VerificationRewardEngine.RuleEvaluation rapidRes = VerificationRewardEngine.evaluateRules(rapidIn);
        assertEquals(VerificationOutcome.Status.FLAGGED_FOR_REVIEW, rapidRes.status);
    }

    @Test
    public void verification_rejectsDailyCapAndBannedUser() {
        VerificationRewardEngine.RuleInput capIn = baseValidInput();
        capIn.actionsUsedToday = 10;
        assertEquals(VerificationOutcome.Status.REJECTED_DAILY_CAP,
                VerificationRewardEngine.evaluateRules(capIn).status);

        VerificationRewardEngine.RuleInput bannedIn = baseValidInput();
        bannedIn.accountStatus = "SUSPENDED";
        assertEquals(VerificationOutcome.Status.REJECTED_ACCOUNT_BLOCKED,
                VerificationRewardEngine.evaluateRules(bannedIn).status);
    }

    @Test
    public void streakCalculation_updatesAndBreaksOnInactivity() {
        assertEquals(14, VerificationRewardEngine.computeNextStreak(14, "2026-12-13", "2026-12-13"));
        assertEquals(15, VerificationRewardEngine.computeNextStreak(14, "2026-12-12", "2026-12-13"));
        assertEquals(1, VerificationRewardEngine.computeNextStreak(14, "2026-12-10", "2026-12-13"));
    }
}
