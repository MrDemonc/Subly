package com.demonlab.subly.ui.conversations

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.demonlab.subly.data.Conversation
import com.demonlab.subly.data.SmsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ConversationsUiState(
  val conversations: List<Conversation> = emptyList(),
  val loading: Boolean = true,
  val query: String = "",
  val error: Boolean = false,
) {
  val unreadCount: Int
    get() = conversations.sumOf { it.unreadCount }

  val filtered: List<Conversation>
    get() {
      val term = query.trim()
      if (term.isEmpty()) return conversations
      return conversations.filter { conversation ->
        conversation.title.contains(term, ignoreCase = true) ||
          conversation.address.contains(term, ignoreCase = true) ||
          conversation.snippet.contains(term, ignoreCase = true)
      }
    }
}

class ConversationsViewModel(
  private val repository: SmsRepository,
) : ViewModel() {

  private val _state = MutableStateFlow(ConversationsUiState())
  val state: StateFlow<ConversationsUiState> = _state.asStateFlow()

  init {
    viewModelScope.launch {
      repository.observeChanges().collectLatest {
        load()
      }
    }
  }

  private suspend fun load() {
    _state.update { current ->
      current.copy(loading = current.conversations.isEmpty())
    }
    val result = runCatching { repository.loadConversations() }
    result.onSuccess { conversations ->
      _state.update {
        it.copy(conversations = conversations, loading = false, error = false)
      }
    }.onFailure {
      _state.update { it.copy(loading = false, error = true) }
    }
  }

  fun setQuery(query: String) {
    _state.update { it.copy(query = query) }
  }

  fun refresh() {
    viewModelScope.launch { load() }
  }

  companion object {
    fun factory(repository: SmsRepository): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
          ConversationsViewModel(repository) as T
      }
  }
}
