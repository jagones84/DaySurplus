package com.daysurp.app.ui.screen

import android.content.Context
import android.graphics.Color
import android.widget.TextView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.daysurp.app.R
import com.daysurp.app.domain.model.CategorySlice
import com.daysurp.app.domain.model.TimeFrame
import com.daysurp.app.ui.viewmodel.ChartViewModel
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.components.MarkerView
import com.github.mikephil.charting.components.YAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import com.github.mikephil.charting.formatter.ValueFormatter
import com.github.mikephil.charting.highlight.Highlight
import com.github.mikephil.charting.utils.ColorTemplate
import com.github.mikephil.charting.utils.MPPointF
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

@Composable
fun ChartScreen(viewModel: ChartViewModel) {
    val chartStats by viewModel.chartStats.collectAsState()
    val timeFrame by viewModel.timeFrame.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = stringResource(R.string.performance_chart),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        Text(
            text = stringResource(R.string.chart_aggregation),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        // Scrollable so the chips keep their natural width: in a constrained Row the
        // longest label ("Yearly"/"Annuale") wrapped onto two lines.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TimeFrame.entries.forEach { frame ->
                TimeFrameChip(
                    text = timeFrameLabel(frame),
                    isSelected = timeFrame == frame,
                    onClick = { viewModel.setTimeFrame(frame) }
                )
            }
        }

        val stats = chartStats

        // MPAndroidChart works on raw ARGB ints, so resolve the palette once here
        // and re-apply it inside AndroidView's update block on every theme change.
        val axisTextColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
        val axisGridColor = MaterialTheme.colorScheme.outlineVariant.toArgb()
        val surplusLineColor = MaterialTheme.colorScheme.primary.toArgb()
        val expenseLineColor = MaterialTheme.colorScheme.error.toArgb()
        val incomeLineColor = MaterialTheme.colorScheme.tertiary.toArgb()
        val surplusLabel = stringResource(R.string.chart_legend_surplus)
        val expenseLabel = stringResource(R.string.chart_legend_expenses)
        val incomeLabel = stringResource(R.string.chart_legend_income)

        if (stats != null) {
            val topCategory = stats.categoryExpenses.firstOrNull()

            Text(
                text = stringResource(R.string.saving_ratio, stats.savingsRatio * 100),
                modifier = Modifier.padding(vertical = 4.dp)
            )
            Text(
                text = stringResource(R.string.total_expenses, stats.totalExpenses),
                modifier = Modifier.padding(vertical = 4.dp)
            )
            Text(
                text = stringResource(R.string.total_income, stats.totalIncome),
                modifier = Modifier.padding(vertical = 4.dp)
            )
            Text(
                text = stringResource(R.string.average_surplus, stats.avgSurplus),
                modifier = Modifier.padding(vertical = 4.dp)
            )
            Text(
                text = stringResource(R.string.surplus_std_dev, stats.surplusStdDev),
                modifier = Modifier.padding(vertical = 8.dp)
            )
            if (topCategory != null) {
                Text(
                    text = stringResource(R.string.top_expense_category, topCategory.category, topCategory.percentage * 100),
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                Text(
                    text = stringResource(R.string.active_expense_categories, stats.categoryExpenses.size),
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }

            AndroidView(
                factory = { context ->
                    LineChart(context).apply {
                        setNoDataText(context.getString(R.string.chart_no_data))
                        description.isEnabled = false
                        marker = DaySurpMarkerView(context)
                        isHighlightPerTapEnabled = true
                        isHighlightPerDragEnabled = true
                        axisRight.isEnabled = true
                        axisRight.setDrawGridLines(false)
                        axisRight.axisMinimum = 0f
                    }
                },
                update = { chart ->
                    chart.setNoDataTextColor(axisTextColor)
                    chart.xAxis.textColor = axisTextColor
                    chart.xAxis.gridColor = axisGridColor
                    chart.xAxis.valueFormatter = object : ValueFormatter() {
                        private val format = SimpleDateFormat("dd/MM", Locale.getDefault())
                        override fun getFormattedValue(value: Float): String =
                            format.format(Date(epochMsFromChartX(value)))
                    }

                    // Left Y-axis: running surplus. Right Y-axis: income and expenses.
                    chart.axisLeft.textColor = axisTextColor
                    chart.axisLeft.gridColor = axisGridColor
                    chart.axisRight.textColor = axisTextColor
                    chart.axisRight.gridColor = axisGridColor
                    chart.legend.textColor = axisTextColor

                    if (stats.points.isNotEmpty()) {
                        val surplusEntries = stats.points.map { Entry(chartX(it.date), it.surplus.toFloat()) }
                        val expenseEntries = stats.points.map { Entry(chartX(it.date), it.expense.toFloat()) }
                        val incomeEntries = stats.points.map { Entry(chartX(it.date), it.income.toFloat()) }

                        // Calculate range for Left Axis (Surplus)
                        val minSurplus = stats.points.minOf { it.surplus }.toFloat()
                        val maxSurplus = stats.points.maxOf { it.surplus }.toFloat()

                        // Ensure 0 is included
                        val axisMin = min(0f, minSurplus)
                        val axisMax = max(0f, maxSurplus)

                        // Add some padding (10%)
                        val range = axisMax - axisMin
                        val padding = if (range == 0f) 10f else range * 0.1f

                        chart.axisLeft.axisMinimum = axisMin - padding
                        chart.axisLeft.axisMaximum = axisMax + padding

                        val surplusSet = LineDataSet(surplusEntries, surplusLabel).apply {
                            color = surplusLineColor
                            valueTextColor = surplusLineColor
                            setCircleColor(surplusLineColor)
                            lineWidth = 2f
                            axisDependency = YAxis.AxisDependency.LEFT
                            setDrawValues(false)
                            setDrawCircles(true)
                        }

                        val expenseSet = LineDataSet(expenseEntries, expenseLabel).apply {
                            color = expenseLineColor
                            valueTextColor = expenseLineColor
                            setCircleColor(expenseLineColor)
                            lineWidth = 2f
                            axisDependency = YAxis.AxisDependency.RIGHT
                            setDrawValues(false)
                            setDrawCircles(true)
                        }

                        val incomeSet = LineDataSet(incomeEntries, incomeLabel).apply {
                            color = incomeLineColor
                            valueTextColor = incomeLineColor
                            setCircleColor(incomeLineColor)
                            lineWidth = 2f
                            axisDependency = YAxis.AxisDependency.RIGHT
                            setDrawValues(false)
                            setDrawCircles(true)
                        }

                        chart.data = LineData(surplusSet, expenseSet, incomeSet)
                        chart.invalidate()
                    } else {
                        chart.clear()
                        chart.invalidate()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp)
            )

            Text(
                text = stringResource(R.string.expense_categories),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 20.dp, bottom = 8.dp)
            )

            if (stats.categoryExpenses.isNotEmpty()) {
                CategoryPieChart(
                    title = stringResource(R.string.pie_expenses),
                    emptyText = stringResource(R.string.pie_no_expense_categories),
                    slices = stats.categoryExpenses
                )

                Column(modifier = Modifier.fillMaxWidth()) {
                    stats.categoryExpenses.forEach { slice ->
                        Text(
                            text = stringResource(
                                R.string.category_slice_line,
                                slice.category,
                                slice.total,
                                slice.percentage * 100,
                                slice.monthlyAverage
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.no_expense_data),
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }

            Text(
                text = stringResource(R.string.income_categories),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 20.dp, bottom = 8.dp)
            )

            if (stats.categoryIncome.isNotEmpty()) {
                CategoryPieChart(
                    title = stringResource(R.string.pie_income),
                    emptyText = stringResource(R.string.pie_no_income_categories),
                    slices = stats.categoryIncome
                )

                Column(modifier = Modifier.fillMaxWidth()) {
                    stats.categoryIncome.forEach { slice ->
                        Text(
                            text = stringResource(
                                R.string.category_slice_line,
                                slice.category,
                                slice.total,
                                slice.percentage * 100,
                                slice.monthlyAverage
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.no_income_data),
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }

            Text(
                text = stringResource(R.string.analytics_period),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 20.dp, bottom = 8.dp)
            )

            if (stats.topExpenseDescriptions.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.top_expense_descriptions),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                stats.topExpenseDescriptions.forEach { metric ->
                    Text(
                        text = stringResource(R.string.metric_line, metric.label, metric.total),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.no_expense_description_data),
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }

            if (stats.topExpenseDays.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.top_expense_days),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                )
                stats.topExpenseDays.forEach { metric ->
                    Text(
                        text = stringResource(R.string.metric_line, metric.label, metric.total),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.no_expense_day_data),
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun timeFrameLabel(frame: TimeFrame): String = when (frame) {
    TimeFrame.Day -> stringResource(R.string.tf_daily)
    TimeFrame.Week -> stringResource(R.string.tf_weekly)
    TimeFrame.Month -> stringResource(R.string.tf_monthly)
    TimeFrame.Year -> stringResource(R.string.tf_yearly)
}

@Composable
private fun CategoryPieChart(
    title: String,
    emptyText: String,
    slices: List<CategorySlice>
) {
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface.toArgb()
    val surfaceColor = MaterialTheme.colorScheme.surface.toArgb()

    AndroidView(
        factory = { context ->
            PieChart(context).apply {
                setNoDataText(emptyText)
                setNoDataTextColor(onSurfaceColor)
                description.isEnabled = false
                legend.isEnabled = false
                setEntryLabelColor(Color.WHITE)
                setUsePercentValues(true)
                isDrawHoleEnabled = true
                setHoleColor(surfaceColor)
                centerText = title
                setCenterTextColor(onSurfaceColor)
            }
        },
        update = { pieChart ->
            val entries = slices.map {
                PieEntry(it.total.toFloat(), it.category)
            }
            val dataSet = PieDataSet(entries, title).apply {
                colors = ColorTemplate.MATERIAL_COLORS.toList() + ColorTemplate.COLORFUL_COLORS.toList()
                valueTextColor = Color.WHITE
                valueTextSize = 12f
                sliceSpace = 2f
            }
            pieChart.data = PieData(dataSet)
            pieChart.invalidate()
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(320.dp)
    )
}

// Chart X values are expressed as days since the Unix epoch. Epoch milliseconds
// need 41 bits, which Float cannot hold, so passing them directly would collapse
// points that are only minutes apart and round every axis label.
private const val MILLIS_PER_DAY = 86_400_000.0

private fun chartX(epochMs: Long): Float = (epochMs / MILLIS_PER_DAY).toFloat()

private fun epochMsFromChartX(value: Float): Long = (value.toDouble() * MILLIS_PER_DAY).toLong()

private class DaySurpMarkerView(context: Context) : MarkerView(context, R.layout.chart_marker) {
    private val format = SimpleDateFormat("dd/MM", Locale.getDefault())

    override fun refreshContent(entry: Entry?, highlight: Highlight?) {
        val date = format.format(Date(epochMsFromChartX(entry?.x ?: 0f)))
        val amount = String.format(Locale.getDefault(), "%.2f €", entry?.y ?: 0f)
        findViewById<TextView>(R.id.markerText)?.text = "$date - $amount"
        super.refreshContent(entry, highlight)
    }

    override fun getOffset(): MPPointF {
        return MPPointF((-width / 2).toFloat(), (-height).toFloat())
    }
}

@Composable
fun TimeFrameChip(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
