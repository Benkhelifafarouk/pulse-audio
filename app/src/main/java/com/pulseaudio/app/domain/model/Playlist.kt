package com.pulseaudio.app.domain.model

data class Playlist(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
    val trackCount: Int = 0,
)
