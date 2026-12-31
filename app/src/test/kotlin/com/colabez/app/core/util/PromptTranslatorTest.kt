package com.colabez.app.core.util

import org.junit.Assert.assertEquals
import org.junit.Test

class PromptTranslatorTest {

    @Test
    fun normalizeModelInputExtractsOwnerRepoFromHuggingFaceUrl() {
        assertEquals(
            "stabilityai/sdxl-turbo",
            PromptTranslator.normalizeModelInput("https://huggingface.co/stabilityai/sdxl-turbo"),
        )
        assertEquals(
            "black-forest-labs/FLUX.1-schnell",
            PromptTranslator.normalizeModelInput("https://huggingface.co/black-forest-labs/FLUX.1-schnell/tree/main"),
        )
        assertEquals(
            "Lykon/dreamshaper-8",
            PromptTranslator.normalizeModelInput("Lykon/dreamshaper-8"),
        )
        assertEquals(
            "/content/localmind_models/my_model.safetensors",
            PromptTranslator.normalizeModelInput("/content/localmind_models/my_model.safetensors"),
        )
        assertEquals(
            "Heartsync/NSFW-Uncensored",
            PromptTranslator.normalizeModelInput("Heartsync/NSFW-Uncensored\n       noobai-rou-\n       noobai-rou-wei-illustrious-xl-v50-sdxl"),
        )
        assertEquals(
            "Heartsync/NSFW-Uncensored",
            PromptTranslator.normalizeModelInput("  \nhttps://huggingface.co/Heartsync/NSFW-Uncensored/tree/main extra"),
        )
    }

    @Test
    fun parseTranslateResponseJoinsSegments() {
        val sample = """[[["astronaut cat ","kucing astronot ",null,null,10],["in a neon city","di kota neon",null,null,10]],null,"id"]"""
        assertEquals("astronaut cat in a neon city", PromptTranslator.parseTranslateResponse(sample))
    }
}
