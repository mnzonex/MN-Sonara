package com.mnzonex.sonara.domain.model

data class ListeningTimeStats(
    val todayMs: Long = 0L,
    val monthMs: Long = 0L,
    val yearMs: Long = 0L,
    val lifetimeMs: Long = 0L
)
