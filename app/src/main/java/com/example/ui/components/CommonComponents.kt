package com.example.ui.components

import android.view.ViewTreeObserver
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import coil.compose.AsyncImage
import com.example.domain.BikeCareCalculations
import com.example.domain.BikeComponent
import com.example.domain.Formatters
import com.example.domain.HealthStatus
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.Emerald600
import com.example.ui.theme.GoodEmerald
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate300
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate900
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

fun healthColor(percent: Int): Color = when (BikeCareCalculations.healthStatus(percent)) {
    HealthStatus.GOOD -> GoodEmerald
    HealthStatus.WARNING -> WarningAmber
    HealthStatus.CRITICAL -> CriticalRed
}

@Composable
fun HealthRing(
    percent: Int,
    size: Dp,
    strokeWidth: Dp,
    modifier: Modifier = Modifier,
    label: String? = null,
    trackColor: Color = Slate700,
    textColor: Color = Color.White,
    labelColor: Color = Slate400
) {
    val clamped = percent.coerceIn(0, 100)
    val animatedProgress by animateFloatAsState(
        targetValue = clamped / 100f,
        animationSpec = spring(stiffness = 220f),
        label = "health_ring"
    )
    val arcColor = healthColor(clamped)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = arcColor,
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$clamped%",
                color = textColor,
                fontWeight = FontWeight.Bold,
                fontSize = if (size >= 110.dp) 26.sp else 18.sp
            )
            if (!label.isNullOrBlank()) {
                Text(
                    text = label,
                    color = labelColor,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
fun ComponentProgressCard(
    component: BikeComponent,
    bikeTotalKm: Double,
    showInstallDate: Boolean = false,
    showActions: Boolean = false,
    onReplace: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val health = BikeCareCalculations.componentHealthPercent(bikeTotalKm, component)
    val usageKm = BikeCareCalculations.componentUsageKm(bikeTotalKm, component)
    val lifespanKm = BikeCareCalculations.effectiveLifespanKm(component)
    val remainingKm = BikeCareCalculations.remainingKm(bikeTotalKm, component)
    val color = healthColor(health)
    val progressFraction = (health / 100f).coerceIn(0f, 1f)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Slate100),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = component.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = Slate900
                    )
                    if (showInstallDate && component.installDate.isNotBlank()) {
                        Text(
                            text = "Instalado em ${Formatters.formatDatePtBr(component.installDate)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate400
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "$health%",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = color
                    )
                    if (showActions) {
                        Spacer(modifier = Modifier.width(4.dp))
                        if (onReplace != null) {
                            IconButton(
                                onClick = onReplace,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("replace_component_${component.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Autorenew,
                                    contentDescription = "Registrar troca do componente",
                                    tint = Emerald600,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (onEdit != null) {
                            IconButton(
                                onClick = onEdit,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("edit_component_${component.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Editar componente",
                                    tint = Slate500,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (onDelete != null) {
                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("delete_component_${component.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Excluir componente",
                                    tint = CriticalRed,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Slate100)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(color)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${Formatters.formatNumber(usageKm)} / ${Formatters.formatKm(lifespanKm)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate500
                )
                Text(
                    text = "${Formatters.formatKm(remainingKm)} restante",
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate400
                )
            }

            if (showActions && !component.notes.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = component.notes,
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = Slate500
                )
            }
        }
    }
}

@Composable
fun DeleteConfirmationDialog(
    title: String,
    message: String = "Esta ação não pode ser desfeita.",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = Slate900
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = Slate500
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = CriticalRed),
                modifier = Modifier.testTag("confirm_delete_button")
            ) {
                Text("Excluir", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = Slate500),
                modifier = Modifier.testTag("cancel_delete_button")
            ) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun ReplaceComponentDialog(
    component: BikeComponent,
    bikeTotalKm: Double,
    onConfirm: (calibratedLifespanKm: Double?) -> Unit,
    onDismiss: () -> Unit
) {
    val usedKm = BikeCareCalculations.componentUsageKm(bikeTotalKm, component)
    val currentLifespan = BikeCareCalculations.effectiveLifespanKm(component)
    val roundedUsedKm = ((usedKm / 100.0).roundToInt() * 100).toDouble()
    val canCalibrate = roundedUsedKm >= 200.0 && abs(roundedUsedKm - currentLifespan) >= 200.0

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Text(
                text = "Registrar troca de ${component.displayName}?",
                style = MaterialTheme.typography.titleMedium,
                color = Slate900
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "A peça atual rodou ${Formatters.formatKm(usedKm)} (meta atual: ${Formatters.formatKm(currentLifespan)}). O desgaste será zerado a partir do odômetro atual (${Formatters.formatKm(bikeTotalKm)}).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Slate500
                )
                if (canCalibrate) {
                    Text(
                        text = "Você também pode calibrar a nova meta com base nesse desgaste real (${Formatters.formatKm(roundedUsedKm)}).",
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate700
                    )
                }
            }
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                TextButton(
                    onClick = { onConfirm(null) },
                    colors = ButtonDefaults.textButtonColors(contentColor = Emerald600),
                    modifier = Modifier.testTag("confirm_replace_component_button")
                ) {
                    Text("Zerar (${Formatters.formatKm(currentLifespan)})", fontWeight = FontWeight.SemiBold)
                }
                if (canCalibrate) {
                    TextButton(
                        onClick = { onConfirm(roundedUsedKm) },
                        colors = ButtonDefaults.textButtonColors(contentColor = Emerald600),
                        modifier = Modifier.testTag("confirm_calibrate_replace_button")
                    ) {
                        Text("Zerar e calibrar (${Formatters.formatKm(roundedUsedKm)})", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = Slate500)
            ) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun PhotoPreviewDialog(
    photoUrl: String,
    title: String,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.9f))
                .clickable(onClick = onDismiss)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = photoUrl,
                contentDescription = title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
            )
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 16.dp),
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.2f)
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Fechar imagem",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
fun ModalSheetKeyboardBackHandler(
    onKeyboardOpenChanged: (Boolean) -> Unit
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    val composeImeOpen = WindowInsets.ime.getBottom(density) > 0
    var viewImeOpen by remember(view) {
        mutableStateOf(
            ViewCompat.getRootWindowInsets(view)?.isVisible(WindowInsetsCompat.Type.ime()) == true
        )
    }

    DisposableEffect(view) {
        val listener = ViewTreeObserver.OnGlobalLayoutListener {
            val isVisible = ViewCompat.getRootWindowInsets(view)
                ?.isVisible(WindowInsetsCompat.Type.ime()) == true
            if (viewImeOpen != isVisible) {
                viewImeOpen = isVisible
            }
        }
        view.viewTreeObserver.addOnGlobalLayoutListener(listener)
        onDispose {
            view.viewTreeObserver.removeOnGlobalLayoutListener(listener)
        }
    }

    val isKeyboardOpen = composeImeOpen || viewImeOpen

    LaunchedEffect(isKeyboardOpen) {
        onKeyboardOpenChanged(isKeyboardOpen)
    }

    BackHandler(enabled = isKeyboardOpen) {
        keyboardController?.hide()
        focusManager.clearFocus(force = true)
    }
}

@Composable
fun rememberSheetTopScrollGuard(scrollState: ScrollState): NestedScrollConnection {
    val guard = remember(scrollState) { SheetTopScrollGuard(scrollState) }
    LaunchedEffect(scrollState.isScrollInProgress) {
        if (!scrollState.isScrollInProgress) {
            guard.resetWhenIdle()
        }
    }
    return guard
}

private class SheetTopScrollGuard(
    private val scrollState: ScrollState
) : NestedScrollConnection {
    private var hasTrackedGestureStart = false
    private var canDismissFromThisGesture = true

    fun resetWhenIdle() {
        hasTrackedGestureStart = false
        canDismissFromThisGesture = scrollState.value == 0
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (!hasTrackedGestureStart) {
            hasTrackedGestureStart = true
            canDismissFromThisGesture = scrollState.value == 0
        }
        return Offset.Zero
    }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource
    ): Offset {
        if (consumed.y != 0f || scrollState.value > 0) {
            canDismissFromThisGesture = false
        }
        return if (available.y > 0f && (!canDismissFromThisGesture || scrollState.value > 0)) {
            Offset(0f, available.y)
        } else {
            Offset.Zero
        }
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        val consumeRemaining = available.y > 0f && (!canDismissFromThisGesture || scrollState.value > 0)
        hasTrackedGestureStart = false
        canDismissFromThisGesture = scrollState.value == 0
        return if (consumeRemaining) Velocity(0f, available.y) else Velocity.Zero
    }
}

@Composable
fun AppFormBottomSheet(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val dismissThresholdPx = with(density) { 120.dp.toPx() }
    val offsetY = remember { Animatable(0f) }

    val composeImeOpen = WindowInsets.ime.getBottom(density) > 0
    var viewImeOpen by remember(view) {
        mutableStateOf(
            ViewCompat.getRootWindowInsets(view)?.isVisible(WindowInsetsCompat.Type.ime()) == true
        )
    }

    DisposableEffect(view) {
        val listener = ViewTreeObserver.OnGlobalLayoutListener {
            val isVisible = ViewCompat.getRootWindowInsets(view)
                ?.isVisible(WindowInsetsCompat.Type.ime()) == true
            if (viewImeOpen != isVisible) {
                viewImeOpen = isVisible
            }
        }
        view.viewTreeObserver.addOnGlobalLayoutListener(listener)
        onDispose {
            view.viewTreeObserver.removeOnGlobalLayoutListener(listener)
        }
    }

    val isKeyboardOpen = composeImeOpen || viewImeOpen

    BackHandler(enabled = true) {
        if (isKeyboardOpen) {
            keyboardController?.hide()
            focusManager.clearFocus(force = true)
        } else {
            onDismiss()
        }
    }

    var hasTrackedGestureStart by remember { mutableStateOf(false) }
    var canDismissFromThisGesture by remember { mutableStateOf(true) }

    LaunchedEffect(scrollState.isScrollInProgress) {
        if (!scrollState.isScrollInProgress) {
            hasTrackedGestureStart = false
            canDismissFromThisGesture = scrollState.value == 0
            if (offsetY.value > 0f) {
                if (offsetY.value > dismissThresholdPx) {
                    onDismiss()
                } else {
                    offsetY.animateTo(0f, spring())
                }
            }
        }
    }

    val sheetNestedScroll = remember(scrollState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!hasTrackedGestureStart) {
                    hasTrackedGestureStart = true
                    canDismissFromThisGesture = scrollState.value == 0
                }
                if (offsetY.value > 0f && available.y < 0f) {
                    val newOffset = (offsetY.value + available.y).coerceAtLeast(0f)
                    val consumedY = newOffset - offsetY.value
                    scope.launch { offsetY.snapTo(newOffset) }
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (consumed.y != 0f || scrollState.value > 0) {
                    canDismissFromThisGesture = false
                }
                if (available.y > 0f) {
                    if (canDismissFromThisGesture && scrollState.value == 0 && source == NestedScrollSource.UserInput) {
                        scope.launch {
                            offsetY.snapTo((offsetY.value + available.y).coerceAtLeast(0f))
                        }
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val shouldConsume = available.y > 0f && (!canDismissFromThisGesture || scrollState.value > 0)
                if (offsetY.value > 0f) {
                    if (offsetY.value > dismissThresholdPx || (canDismissFromThisGesture && available.y > 1200f)) {
                        onDismiss()
                    } else {
                        offsetY.animateTo(0f, spring())
                    }
                }
                hasTrackedGestureStart = false
                canDismissFromThisGesture = scrollState.value == 0
                return if (shouldConsume || offsetY.value > 0f) Velocity(0f, available.y) else Velocity.Zero
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.36f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .statusBarsPadding()
                .padding(top = 24.dp)
                .offset { IntOffset(0, offsetY.value.roundToInt()) }
                .imePadding(),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = Color.White,
            shadowElevation = 16.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .draggable(
                            orientation = Orientation.Vertical,
                            state = rememberDraggableState { delta ->
                                scope.launch {
                                    offsetY.snapTo((offsetY.value + delta).coerceAtLeast(0f))
                                }
                            },
                            onDragStopped = { velocity ->
                                scope.launch {
                                    if (offsetY.value > dismissThresholdPx || velocity > 1200f) {
                                        onDismiss()
                                    } else {
                                        offsetY.animateTo(0f, spring())
                                    }
                                }
                            }
                        )
                        .padding(top = 12.dp, bottom = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 36.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background(Slate300)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .nestedScroll(sheetNestedScroll)
                        .navigationBarsPadding()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content
                )
            }
        }
    }
}
