package com.example

import com.example.backend.validation.InputValidators
import com.example.backend.validation.StorageBucket
import com.example.backend.validation.ValidationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InputValidatorsTest {

    @Test
    fun normalizeToE164_handlesMalawiLocalAndInternationalFormats() {
        val localLeadingZero = InputValidators.normalizeToE164("+265", "0999 123 456")
        assertTrue(localLeadingZero is ValidationResult.Valid)
        assertEquals("+265999123456", (localLeadingZero as ValidationResult.Valid).value)

        val localNoZero = InputValidators.normalizeToE164("+265", "888-765-432")
        assertTrue(localNoZero is ValidationResult.Valid)
        assertEquals("+265888765432", (localNoZero as ValidationResult.Valid).value)

        val alreadyFull = InputValidators.normalizeToE164("+265", "+265 999 123 456")
        assertTrue(alreadyFull is ValidationResult.Valid)
        assertEquals("+265999123456", (alreadyFull as ValidationResult.Valid).value)

        val tooShortMalawi = InputValidators.normalizeToE164("+265", "9912")
        assertTrue(tooShortMalawi is ValidationResult.Invalid)
    }

    @Test
    fun normalizeAndValidateUsername_lowercasesAndStripsAtPrefix() {
        val valid = InputValidators.normalizeAndValidateUsername("  @Chisomo_Mw.99 ")
        assertTrue(valid is ValidationResult.Valid)
        assertEquals("chisomo_mw.99", (valid as ValidationResult.Valid).value)

        val tooShort = InputValidators.normalizeAndValidateUsername("@ab")
        assertTrue(tooShort is ValidationResult.Invalid)

        val badChars = InputValidators.normalizeAndValidateUsername("bad user!")
        assertTrue(badChars is ValidationResult.Invalid)
    }

    @Test
    fun validateOtpCode_requiresSixDigits() {
        val ok = InputValidators.validateOtpCode("12-34 56")
        assertTrue(ok is ValidationResult.Valid)
        assertEquals("123456", (ok as ValidationResult.Valid).value)

        val short = InputValidators.validateOtpCode("12345")
        assertTrue(short is ValidationResult.Invalid)
    }

    @Test
    fun validateUpload_enforcesMimeAllowlistAndBucketMaxSizes() {
        val okAvatar = InputValidators.validateUpload(StorageBucket.AVATARS, "image/jpeg", 1024L * 1024L)
        assertTrue(okAvatar is ValidationResult.Valid)

        val oversizedAvatar = InputValidators.validateUpload(StorageBucket.AVATARS, "image/png", 6L * 1024L * 1024L)
        assertTrue(oversizedAvatar is ValidationResult.Invalid)

        val disallowedMime = InputValidators.validateUpload(StorageBucket.POST_MEDIA, "application/x-msdownload", 512L)
        assertTrue(disallowedMime is ValidationResult.Invalid)

        val emptyFile = InputValidators.validateUpload(StorageBucket.CHAT_ATTACHMENTS, "application/pdf", 0L)
        assertTrue(emptyFile is ValidationResult.Invalid)
    }
}
