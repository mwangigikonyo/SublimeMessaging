package com.example.sublimemessaging.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class MessageRepository(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    fun getMessages(): List<Message> {
        val json = prefs.getString(KEY_MESSAGES, null) ?: return emptyList()
        val type = object : TypeToken<List<Message>>() {}.type
        return gson.fromJson(json, type)
    }

    fun saveMessages(messages: List<Message>) {
        prefs.edit().putString(KEY_MESSAGES, gson.toJson(messages)).apply()
    }

    fun addMessage(message: Message) {
        val list = getMessages().toMutableList()
        list.add(message)
        saveMessages(list)
    }

    fun updateMessage(message: Message) {
        val list = getMessages().toMutableList()
        val idx = list.indexOfFirst { it.id == message.id }
        if (idx != -1) {
            list[idx] = message
            saveMessages(list)
        }
    }

    fun deleteMessage(id: String) {
        saveMessages(getMessages().filter { it.id != id })
    }

    companion object {
        private const val PREFS_NAME = "sublime_messaging_prefs"
        private const val KEY_MESSAGES = "messages"
    }
}
