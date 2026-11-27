package com.example

import com.example.core.GroupRole
import com.example.core.MalawiPhoneUtils
import com.example.core.MoneyFormatter
import com.example.core.PasswordSecurity
import com.example.core.RolePermissions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class FidoDomainUnitTest {

    @Test
    fun malawiPhoneValidationAndNormalization_works() {
        assertEquals("+265999123456", MalawiPhoneUtils.normalize("0999 123 456"))
        assertEquals("+265888123456", MalawiPhoneUtils.normalize("+265 888 123 456"))
        assertTrue(MalawiPhoneUtils.isValidMalawiPhone("0999123456"))
        assertTrue(MalawiPhoneUtils.isValidMalawiPhone("+265888123456"))
        assertFalse(MalawiPhoneUtils.isValidMalawiPhone("12345"))
        assertEquals("Airtel Malawi", MalawiPhoneUtils.detectNetwork("0999123456"))
        assertEquals("TNM", MalawiPhoneUtils.detectNetwork("0888123456"))
    }

    @Test
    fun mwkDecimalMoneyCalculations_areExact() {
        val total = MoneyFormatter.calculateLoanTotal(BigDecimal("120000.00"), BigDecimal("10.00"))
        assertEquals(BigDecimal("132000.00"), total)
        assertEquals("MWK 132,000.00", MoneyFormatter.formatMwk(total))
        val installment = MoneyFormatter.calculateMonthlyInstallment(total, 3)
        assertEquals(BigDecimal("44000.00"), installment)
    }

    @Test
    fun passwordHashingAndVerification_succeeds() {
        val salt = PasswordSecurity.generateSalt()
        val hash = PasswordSecurity.hashPassword("Fido2026!", salt)
        assertTrue(PasswordSecurity.verifyPassword("Fido2026!", salt, hash))
        assertFalse(PasswordSecurity.verifyPassword("WrongPass", salt, hash))
    }

    @Test
    fun rolePermissions_enforceBoundaries() {
        val member = listOf(GroupRole.MEMBER)
        val treasurer = listOf(GroupRole.TREASURER)
        val chair = listOf(GroupRole.CHAIRPERSON)

        assertFalse(RolePermissions.canRecordContributions(member))
        assertFalse(RolePermissions.canApproveLoans(member))
        assertTrue(RolePermissions.canRecordContributions(treasurer))
        assertFalse(RolePermissions.canApproveLoans(treasurer))
        assertTrue(RolePermissions.canApproveLoans(chair))
        assertTrue(RolePermissions.canManageMeetings(chair))
    }
}
