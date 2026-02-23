package com.stevedaydream.promptassistant.model

sealed class ExtractionState {
    object Idle : ExtractionState()
    object Extracting : ExtractionState()
    object Downloading : ExtractionState()
    object Processing : ExtractionState()
    data class Success(val filePath: String) : ExtractionState()
    data class Error(val message: String) : ExtractionState()
}