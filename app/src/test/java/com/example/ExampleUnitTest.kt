package com.example

import com.example.state.LoyalChatUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun uiState_initializesCleanlyWithoutHardcodedMockSession() {
        val initial = LoyalChatUiState()
        assertFalse(initial.isAuthenticated)
        assertTrue(initial.isAuthChecking)
        assertEquals("+265", initial.selectedCountry.dialCode)
        assertTrue(initial.users.isEmpty())
        assertTrue(initial.conversations.isEmpty())
        assertTrue(initial.newsPosts.isEmpty())
        assertEquals(0, initial.totalUnreadChatsCount)
        assertEquals(0, initial.unreadNotificationsCount)
    }
}
