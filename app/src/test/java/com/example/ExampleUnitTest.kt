package com.example

import com.example.state.LoyalChatViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun viewModel_seedsRealisticSampleData_andHandlesLocalUiInteractions() {
        val vm = LoyalChatViewModel()
        val initial = vm.uiState.value
        assertTrue(initial.users.size >= 15)
        assertTrue(initial.conversations.size >= 10)
        assertTrue(initial.newsPosts.size >= 15)
        assertTrue(initial.notifications.size >= 10)
        assertTrue(initial.callHistory.size >= 10)

        vm.sendMessage("conv_alex", "See you at the coffee shop!")
        val alexMessages = vm.uiState.value.messagesByConversation["conv_alex"].orEmpty()
        assertEquals("See you at the coffee shop!", alexMessages.last().text)

        val beforeLikes = initial.newsPosts.first().likesCount
        vm.togglePostLike(initial.newsPosts.first().id)
        assertEquals(beforeLikes + 1, vm.uiState.value.newsPosts.first().likesCount)
    }
}
