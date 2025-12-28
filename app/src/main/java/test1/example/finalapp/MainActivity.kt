package test1.example.finalapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import test1.example.finalapp.View.screens.PhotoEditorScreen
import test1.example.finalapp.ui.theme.FinalAppTheme

// Main entry point for the photo editor app
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            FinalAppTheme {
                val viewModel: PhotoEditorViewModel = viewModel()
                PhotoEditorScreen(viewModel = viewModel)
            }
        }
    }
}
