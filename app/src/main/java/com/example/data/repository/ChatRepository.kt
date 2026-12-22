package com.example.data.repository

import com.example.data.local.ChatDao
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import com.example.data.model.ChatMessage
import com.example.data.model.MessageRole
import com.example.data.model.PersonaPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ChatRepository(private val chatDao: ChatDao) {

    val conversations: Flow<List<ConversationEntity>> = chatDao.observeConversations()

    fun observeMessages(conversationId: Long): Flow<List<ChatMessage>> =
        chatDao.observeMessages(conversationId).map { list ->
            list.map { it.toDomain() }
        }

    suspend fun getMessages(conversationId: Long): List<ChatMessage> =
        chatDao.getMessages(conversationId).map { it.toDomain() }

    suspend fun getConversation(id: Long): ConversationEntity? =
        chatDao.getConversation(id)

    suspend fun createConversation(
        firstUserPrompt: String,
        persona: PersonaPreset,
    ): Long {
        val now = System.currentTimeMillis()
        val title = generateTitle(firstUserPrompt)
        val snippet = firstUserPrompt.replace("\n", " ").trim().take(90)
        return chatDao.insertConversation(
            ConversationEntity(
                title = title,
                personaId = persona.id,
                lastSnippet = snippet,
                createdAt = now,
                updatedAt = now,
            )
        )
    }

    suspend fun addMessage(
        conversationId: Long,
        role: MessageRole,
        text: String,
        persona: PersonaPreset,
        modelUsed: String? = null,
    ): Long {
        val now = System.currentTimeMillis()
        val id = chatDao.insertMessage(
            MessageEntity(
                conversationId = conversationId,
                role = role.value,
                text = text,
                personaId = persona.id,
                modelUsed = modelUsed,
                timestamp = now,
            )
        )
        val snippet = text.replace(Regex("[#*`]+"), "").replace("\n", " ").trim().take(90)
        chatDao.updateConversationSnippet(conversationId, snippet, now)
        return id
    }

    suspend fun updateConversationPersona(conversationId: Long, persona: PersonaPreset) {
        chatDao.updateConversationPersona(conversationId, persona.id, System.currentTimeMillis())
    }

    suspend fun deleteMessagesFrom(conversationId: Long, fromMessageId: Long) {
        chatDao.deleteMessagesFrom(conversationId, fromMessageId)
    }

    suspend fun deleteMessageById(messageId: Long) {
        chatDao.deleteMessageById(messageId)
    }

    suspend fun deleteConversation(id: Long) {
        chatDao.deleteConversation(id)
    }

    suspend fun deleteAllConversations() {
        chatDao.deleteAllConversations()
    }

    private fun generateTitle(prompt: String): String {
        val clean = prompt.replace("\n", " ").trim()
        return if (clean.length <= 42) clean else clean.take(40).trimEnd() + "…"
    }

    private fun MessageEntity.toDomain(): ChatMessage = ChatMessage(
        id = id,
        conversationId = conversationId,
        role = MessageRole.fromValue(role),
        text = text,
        personaId = personaId,
        modelUsed = modelUsed,
        timestamp = timestamp,
    )
}
