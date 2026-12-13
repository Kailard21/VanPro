package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.TubeQueueApp
import com.example.ui.TubeQueueViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: TubeQueueViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TubeQueueApp(viewModel = viewModel)
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        viewModel.persistPlaybackSnapshot()
    }

    override fun onStop() {
        super.onStop()
        viewModel.persistPlaybackSnapshot()
        // If user closed the PiP window or backgrounded without PiP, pause video cleanly
        if (!isInPictureInPictureMode && !isChangingConfigurations) {
            if (viewModel.uiState.value.isPlaying) {
                viewModel.playerController.pause()
            }
        }
    }
}
