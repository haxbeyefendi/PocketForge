package com.pocketforge.provider.chat

import com.pocketforge.core.model.provider.AuthHeaderStyle
import com.pocketforge.core.model.provider.ProviderProtocol

data class ChatProviderConfig(
    val id: String,
    val protocol: ProviderProtocol,
    val baseUrl: String,
    val apiKey: String?,
    val authHeaderStyle: AuthHeaderStyle,
    val authHeaderName: String?,
    val customHeaders: Map<String, String>,
    val timeoutMillis: Long,
)
