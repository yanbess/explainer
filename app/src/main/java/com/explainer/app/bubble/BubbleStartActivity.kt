package com.explainer.app.bubble

import android.app.Activity
import android.os.Bundle
import android.widget.Toast

/** Невидимая activity: запускает пузырь, когда система не позволяет сделать это прямо из плитки. */
class BubbleStartActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (BubbleService.canRun(this)) {
            runCatching { BubbleService.start(this) }
                .onFailure { Toast.makeText(this, "Не удалось включить пузырь", Toast.LENGTH_SHORT).show() }
        }
        finish()
    }
}
