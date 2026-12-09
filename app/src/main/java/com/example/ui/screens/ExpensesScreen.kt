package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.Formatters
import com.example.domain.MaintenanceRecord
import com.example.ui.UiState
import com.example.ui.theme.ChartPalette
import com.example.ui.theme.Emerald50
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900
import java.util.Calendar
import kotlin.math.max
import kotlin.math.roundToInt

private data class MonthlyExpense(
    val label: String,
    val total: Double
)

private data class BikeExpenseSlice(
    val bikeName: String,
    val total: Double,
    val color: Color
)

@Composable
fun ExpensesScreen(
    maintenanceState: UiState<List<MaintenanceRecord>>
) {
    val records = (maintenanceState as? UiState.Success)?.data ?: emptyList()

    val nowCal = remember { Calendar.getInstance() }
    val currentYear = nowCal.get(Calendar.YEAR)
    val currentMonth = nowCal.get(Calendar.MONTH) + 1

    val thisMonthTotal = remember(records, currentYear, currentMonth) {
        records.filter {
            val ym = Formatters.parseYearMonth(it.date)
            ym != null && ym.first == currentYear && ym.second == currentMonth
        }.sumOf { it.cost }
    }

    val thisYearTotal = remember(records, currentYear) {
        records.filter {
            val ym = Formatters.parseYearMonth(it.date)
            ym != null && ym.first == currentYear
        }.sumOf { it.cost }
    }

    val last6MonthsData = remember(records) {
        Formatters.lastSixMonths().map { (year, month) ->
            val sum = records.filter {
                val ym = Formatters.parseYearMonth(it.date)
                ym != null && ym.first == year && ym.second == month
            }.sumOf { it.cost }
            MonthlyExpense(
                label = Formatters.shortMonthLabelPtBr(month),
                total = sum
            )
        }
    }

    val byBikeSlices = remember(records) {
        records
            .filter { it.cost > 0.0 }
            .groupBy { it.bikeName.ifBlank { "Sem bike" } }
            .map { (name, list) -> name to list.sumOf { it.cost } }
            .sortedByDescending { it.second }
            .mapIndexed { index, (name, total) ->
                BikeExpenseSlice(
                    bikeName = name,
                    total = total,
                    color = ChartPalette[index % ChartPalette.size]
                )
            }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Slate50),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Gastos",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Slate900
                )
                Text(
                    text = "Acompanhe seus investimentos",
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate400
                )
            }
        }

        if (maintenanceState is UiState.Loading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Emerald600)
                }
            }
        } else if (maintenanceState is UiState.Error) {
            item { ErrorBannerCard(message = maintenanceState.message) }
        } else {
            // 2 summary gradient cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SummaryGradientCard(
                        title = "Este mês",
                        value = Formatters.formatCurrencyBrl(thisMonthTotal),
                        gradient = Brush.linearGradient(listOf(Emerald500, Emerald600)),
                        modifier = Modifier.weight(1f)
                    )
                    SummaryGradientCard(
                        title = "Este ano",
                        value = Formatters.formatCurrencyBrl(thisYearTotal),
                        gradient = Brush.linearGradient(listOf(Slate800, Slate900)),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Last 6 months bar chart (always rendered per spec)
            item {
                SixMonthBarChartCard(data = last6MonthsData)
            }

            // By bike donut chart or empty state
            item {
                if (byBikeSlices.isEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Slate100)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Nenhum gasto registrado ainda",
                                style = MaterialTheme.typography.titleMedium,
                                color = Slate900,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Registre manutenções para ver os gastos aqui",
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate500,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    ByBikeDonutCard(slices = byBikeSlices)
                }
            }
        }
    }
}

@Composable
private fun SummaryGradientCard(
    title: String,
    value: String,
    gradient: Brush,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(gradient)
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f)
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun SixMonthBarChartCard(data: List<MonthlyExpense>) {
    var selectedIndex by remember { mutableStateOf<Int?>(null) }
    val maxVal = max(100.0, data.maxOfOrNull { it.total } ?: 100.0)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Slate100)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Últimos 6 meses",
                    style = MaterialTheme.typography.titleMedium,
                    color = Slate900
                )
                val selected = selectedIndex?.let { data.getOrNull(it) }
                if (selected != null) {
                    Surface(
                        shape = CircleShape,
                        color = Emerald50
                    ) {
                        Text(
                            text = "${selected.label}: ${Formatters.formatCurrencyBrl(selected.total)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Emerald700,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                // Y-axis ticks
                Column(
                    modifier = Modifier
                        .height(126.dp)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Text(text = formatAxisK(maxVal), fontSize = 10.sp, color = Slate400)
                    Text(text = formatAxisK(maxVal / 2.0), fontSize = 10.sp, color = Slate400)
                    Text(text = "0", fontSize = 10.sp, color = Slate400)
                }

                // Bars + labels
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom
                ) {
                    data.forEachIndexed { index, item ->
                        val ratio = (item.total / maxVal).toFloat().coerceIn(0f, 1f)
                        val isSelected = selectedIndex == index
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    selectedIndex = if (isSelected) null else index
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(126.dp),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Canvas(
                                    modifier = Modifier
                                        .width(26.dp)
                                        .height(126.dp)
                                ) {
                                    // Subtle baseline
                                    drawLine(
                                        color = Slate200,
                                        start = Offset(0f, size.height),
                                        end = Offset(size.width, size.height),
                                        strokeWidth = 1.dp.toPx()
                                    )
                                    val barHeight = if (item.total > 0) {
                                        max(8.dp.toPx(), size.height * ratio)
                                    } else {
                                        3.dp.toPx()
                                    }
                                    val barColor = when {
                                        item.total <= 0.0 -> Slate200
                                        isSelected -> Emerald600
                                        else -> Emerald500
                                    }
                                    drawRoundRect(
                                        color = barColor,
                                        topLeft = Offset(0f, size.height - barHeight),
                                        size = Size(size.width, barHeight),
                                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = item.label,
                                fontSize = 11.sp,
                                color = if (isSelected) Emerald600 else Slate500,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatAxisK(value: Double): String =
    if (value >= 1000.0) {
        val k = value / 1000.0
        if (k % 1.0 == 0.0) "${k.roundToInt()}k" else String.format(java.util.Locale("pt", "BR"), "%.1fk", k)
    } else {
        value.roundToInt().toString()
    }

@Composable
private fun ByBikeDonutCard(slices: List<BikeExpenseSlice>) {
    val totalAll = slices.sumOf { it.total }.coerceAtLeast(1.0)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Slate100)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Por bicicleta",
                style = MaterialTheme.typography.titleMedium,
                color = Slate900
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Box(
                    modifier = Modifier.size(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 18.dp.toPx()
                        val inset = strokePx / 2f
                        val arcSize = Size(size.width - strokePx, size.height - strokePx)
                        val topLeft = Offset(inset, inset)
                        var startAngle = -90f
                        slices.forEach { slice ->
                            val sweep = ((slice.total / totalAll) * 360.0).toFloat()
                            drawArc(
                                color = slice.color,
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                            )
                            startAngle += sweep
                        }
                    }
                    Text(
                        text = Formatters.formatCurrencyBrl(totalAll),
                        style = MaterialTheme.typography.labelSmall,
                        color = Slate900,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    slices.forEach { slice ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(slice.color)
                                )
                                Text(
                                    text = slice.bikeName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Slate900
                                )
                            }
                            Text(
                                text = Formatters.formatCurrencyBrl(slice.total),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Slate500
                            )
                        }
                    }
                }
            }
        }
    }
}
