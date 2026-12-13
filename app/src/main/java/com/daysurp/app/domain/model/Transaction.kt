package com.daysurp.app.domain.model

import java.util.UUID

data class Transaction(
    val id: String = UUID.randomUUID().toString(),
    val amount: Double,
    val date: Long,
    val description: String,
    val category: String = ""
)
