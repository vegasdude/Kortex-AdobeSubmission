package test1.example.finalapp.View.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch
import test1.example.finalapp.R

// Represents one step in an AI feature tutorial
data class AIFeatureStep(
    val stepNumber: Int,
    val title: String,
    val description: String,
    val imageResId: Int? = null // optional screenshot for this step
)

// Gets the tutorial steps for each AI feature
fun getFeatureSteps(featureName: String): List<AIFeatureStep> {
    return when (featureName) {
        "Background Removal" -> listOf(
            AIFeatureStep(1, "Select Main Subject", "Select the main subject of the image, using the point select or box select option.", R.drawable.bg_removal_step1),
            AIFeatureStep(2, "Point Selection", "Use point select option to select a single subject from the image.", R.drawable.bg_removal_step2),
            AIFeatureStep(3, "Box Selection", "Use box select option to select multiple objects in the image.", R.drawable.bg_removal_step3),
            AIFeatureStep(4, "Manual Painting", "Use manual painting tool to select any additional objects or refine the object selection.", R.drawable.bg_removal_step4),
            AIFeatureStep(5, "Final Result", "The selected area is the main subject and other areas will be removed.", R.drawable.bg_removal_step5)
        )
        "Sectional Edits" -> listOf(
            AIFeatureStep(1, "Select Area", "Click on any object in the image to segment it.", R.drawable.sectional_edits_step1),
            AIFeatureStep(2, "Define Selection", "Refine the object selection using paint brush.", R.drawable.sectional_edits_step2),
            AIFeatureStep(3, "Apply Adjustments", "Replace the selected area with generative AI fill using a prompt", R.drawable.sectional_edits_step3),
            AIFeatureStep(4, "Preview Results", "Or manually adjust the parameters of selected region ", R.drawable.sectional_edits_step4)
        )
        "Object Removal" -> listOf(
            AIFeatureStep(1, "Identify Object", "Select the object from the image that you want to remove, using the point select or box select option.", R.drawable.object_removal_step1),
            AIFeatureStep(2, "Mark for Removal", "Use point select option to select a single subject from the image.", R.drawable.object_removal_step2),
            AIFeatureStep(3, "AI Processing", "Use box select option to select multiple objects in the image", R.drawable.object_removal_step3),
            AIFeatureStep(4, "Content Fill", "Use manual painting tool to select any additional object or refine the object selection", R.drawable.object_removal_step4),
            AIFeatureStep(5, "Final Blend", "The selected area will be removed from the image and the left out area will be in-painted by our model", R.drawable.object_removal_step5)
        )
        "Move Object" -> listOf(
            AIFeatureStep(1, "Select Object", "Click on any object in the image to segment it.", R.drawable.move_object_step1),
            AIFeatureStep(2, "Define Boundaries", "Use point select option to select a single subject from the image.", R.drawable.move_object_step2),
            AIFeatureStep(3, "Choose Destination", "Use box select option to select multiple objects in the image", R.drawable.move_object_step3),
            AIFeatureStep(4, "Background Fill", "Use manual painting tool to select any additional object or refine the object selection", R.drawable.move_object_step4),
            AIFeatureStep(5, "Object Placement", "Extract the selected area from the image.", R.drawable.move_object_step5),
            AIFeatureStep(6, "Final Integration", "Move, Zoom, or rotate the selected object anywhere in the image.", R.drawable.move_object_step6)
        )
        else -> emptyList()
    }
}

// Carousel dialog showing step-by-step instructions for AI features
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AIFeatureStepsCarousel(
    featureName: String,
    onDismiss: () -> Unit
) {
    val steps = remember(featureName) { getFeatureSteps(featureName) }

    if (steps.isEmpty()) {
        // No steps defined? Show simple info instead
        SimpleInfoDialog(featureName = featureName, onDismiss = onDismiss)
        return
    }

    val pagerState = rememberPagerState(pageCount = { steps.size })
    val coroutineScope = rememberCoroutineScope()

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A))
        ) {
            Column(
                modifier = Modifier.padding(20.dp)
            ) {
                // Header with close button only
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Step indicator dots
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    repeat(steps.size) { index ->
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (index == pagerState.currentPage) Color.White
                                    else Color.White.copy(alpha = 0.3f)
                                )
                                .clickable {
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(index)
                                    }
                                }
                        )
                        if (index < steps.size - 1) {
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Pager for steps
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth()
                ) { page ->
                    val step = steps[page]

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {

                        // Step image
                        if (step.imageResId != null) {
                            Image(
                                painter = painterResource(id = step.imageResId),
                                contentDescription = "Step ${step.stepNumber}: ${step.title}",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            // Fallback placeholder if no image is provided
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                                    .background(
                                        Color.White.copy(alpha = 0.1f),
                                        RoundedCornerShape(12.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.PhotoLibrary,
                                    contentDescription = "Step illustration",
                                    tint = Color.White.copy(alpha = 0.5f),
                                    modifier = Modifier.size(48.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Step description
                        Text(
                            text = step.description,
                            fontSize = 14.sp,
                            color = Color.White.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center,
                            lineHeight = 20.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Navigation buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Previous button
                    OutlinedButton(
                        onClick = {
                            coroutineScope.launch {
                                if (pagerState.currentPage > 0) {
                                    pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                }
                            }
                        },
                        enabled = pagerState.currentPage > 0,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = Color.White,
                            disabledContentColor = Color.White.copy(alpha = 0.3f)
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Previous")
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    // Next/Got it button
                    Button(
                        onClick = {
                            coroutineScope.launch {
                                if (pagerState.currentPage < steps.size - 1) {
                                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                } else {
                                    onDismiss()
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF007AFF),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            if (pagerState.currentPage < steps.size - 1) "Next" else "Got it"
                        )
                    }
                }
            }
        }
    }
}

/**
 * Simple info dialog for features without steps
 */
@Composable
fun SimpleInfoDialog(
    featureName: String,
    onDismiss: () -> Unit
) {
    val infoText = when (featureName) {
        "Auto Enhance" -> "Detects lighting, color balance, and overall quality issues, and automatically improves the image in one tap."
        else -> "This AI-powered feature helps you edit your images intelligently."
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A))
        ) {
            Column(
                modifier = Modifier.padding(20.dp)
            ) {
                // Header with close button only
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Show image for Auto Enhance feature
                if (featureName == "Auto Enhance") {
                    Image(
                        painter = painterResource(id = R.drawable.auto_enhance_example),
                        contentDescription = "Auto Enhance Example",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Info text
                Text(
                    text = infoText,
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.8f),
                    lineHeight = 20.sp
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Got it button
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF007AFF),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Got it")
                }
            }
        }
    }
}
