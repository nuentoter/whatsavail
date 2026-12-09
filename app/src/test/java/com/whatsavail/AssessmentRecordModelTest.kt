package com.whatsavail

import com.whatsavail.data.AssessmentFinding
import com.whatsavail.data.AssessmentMode
import com.whatsavail.data.EvidenceConfidence
import org.junit.Assert.assertEquals
import org.junit.Test

class AssessmentRecordModelTest {
    @Test
    fun assessmentModesRemainExplicitlySeparated() {
        assertEquals(3, AssessmentMode.entries.size)
        assertEquals("Passive screening", AssessmentMode.PASSIVE.label)
    }

    @Test
    fun technicalFindingsDoNotDeclarePolicyOrLegalViolation() {
        assertEquals("Connection established", AssessmentFinding.CONNECTED.label)
        assertEquals("Unverified", EvidenceConfidence.UNVERIFIED.label)
    }
}
