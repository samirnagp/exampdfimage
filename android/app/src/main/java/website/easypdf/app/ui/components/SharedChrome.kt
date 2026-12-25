package website.easypdf.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import website.easypdf.app.data.AppTab
import website.easypdf.app.ui.theme.BrandBlue
import website.easypdf.app.ui.theme.BrandCrimson
import website.easypdf.app.ui.theme.BrandTeal
import website.easypdf.app.ui.theme.EasyPdfColors

@Composable
fun EasyPdfLogoMark(modifier: Modifier = Modifier.size(32.dp)) {
    Canvas(modifier = modifier) {
        val sx = size.width / 36f
        val sy = size.height / 36f

        val docPath = Path().apply {
            moveTo(7f * sx, 2f * sy)
            lineTo(17f * sx, 2f * sy)
            lineTo(22f * sx, 7f * sy)
            lineTo(22f * sx, 21f * sy)
            quadraticTo(22f * sx, 23f * sy, 20f * sx, 23f * sy)
            lineTo(7f * sx, 23f * sy)
            quadraticTo(5f * sx, 23f * sy, 5f * sx, 21f * sy)
            lineTo(5f * sx, 4f * sy)
            quadraticTo(5f * sx, 2f * sy, 7f * sx, 2f * sy)
            close()
        }
        drawPath(docPath, color = BrandCrimson)

        val foldPath = Path().apply {
            moveTo(17f * sx, 2f * sy)
            lineTo(22f * sx, 7f * sy)
            lineTo(18f * sx, 7f * sy)
            quadraticTo(17f * sx, 7f * sy, 17f * sx, 6f * sy)
            close()
        }
        drawPath(foldPath, color = Color(0xFFFFB3B4))

        drawRoundRect(
            color = Color.White,
            topLeft = Offset(13f * sx, 12f * sy),
            size = Size(18f * sx, 18f * sy),
            cornerRadius = CornerRadius(3f * sx, 3f * sy),
        )
        drawRoundRect(
            color = BrandBlue,
            topLeft = Offset(13f * sx, 12f * sy),
            size = Size(18f * sx, 18f * sy),
            cornerRadius = CornerRadius(3f * sx, 3f * sy),
            style = Stroke(width = 2.2f * sx),
        )

        val mountain = Path().apply {
            moveTo(16f * sx, 26f * sy)
            lineTo(20.5f * sx, 21f * sy)
            lineTo(23.5f * sx, 24f * sy)
            lineTo(26f * sx, 22f * sy)
            lineTo(28f * sx, 26f * sy)
            close()
        }
        drawPath(mountain, color = BrandTeal)
        drawCircle(color = BrandBlue, radius = 1.8f * sx, center = Offset(24.5f * sx, 17.5f * sy))

        val arrowStroke = Stroke(width = 2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val topArrow = Path().apply {
            moveTo(27f * sx, 4f * sy)
            lineTo(24f * sx, 7f * sy)
            lineTo(27.5f * sx, 7f * sy)
            moveTo(24f * sx, 7f * sy)
            lineTo(24f * sx, 3.5f * sy)
        }
        drawPath(topArrow, color = BrandBlue, style = arrowStroke)

        val botArrow = Path().apply {
            moveTo(7f * sx, 29f * sy)
            lineTo(10f * sx, 26f * sy)
            lineTo(6.5f * sx, 26f * sy)
            moveTo(10f * sx, 26f * sy)
            lineTo(10f * sx, 29.5f * sy)
        }
        drawPath(botArrow, color = BrandBlue, style = arrowStroke)
    }
}

@Composable
fun EasyPdfHeader(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onLogoClick: () -> Unit,
) {
    val c = EasyPdfColors.current
    Surface(color = c.surface) {
        Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onLogoClick() }
                        .padding(end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EasyPdfLogoMark()
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "Easy",
                                color = c.brandNavy,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 18.sp,
                            )
                            Text(
                                text = "PDF",
                                color = c.secondary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 18.sp,
                            )
                        }
                        Text(
                            text = "easypdf.website",
                            color = c.onSurfaceVariant,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 14.sp,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(c.surfaceLow)
                            .border(1.dp, c.outlineVariant, CircleShape)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = c.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "On-device",
                            color = c.primary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }

                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(c.surfaceLow)
                            .border(1.dp, c.outlineVariant, CircleShape),
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = if (isDarkTheme) "Switch to light theme" else "Switch to dark theme",
                            tint = c.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            HorizontalDivider(color = c.outlineVariant, thickness = 1.dp)
        }
    }
}

@Composable
fun EasyPdfBottomNav(
    activeTab: AppTab,
    downloadCount: Int,
    onSelectTab: (AppTab) -> Unit,
) {
    val c = EasyPdfColors.current
    Surface(
        color = c.surfaceLowest,
        shadowElevation = 6.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
            HorizontalDivider(color = c.outlineVariant, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val items = listOf(
                    Triple(AppTab.HOME, "Home", Pair(Icons.Rounded.Home, Icons.Outlined.Home)),
                    Triple(AppTab.UPLOAD, "Upload", Pair(Icons.Rounded.CloudUpload, Icons.Outlined.CloudUpload)),
                    Triple(AppTab.DOWNLOADS, "Downloads", Pair(Icons.Rounded.Download, Icons.Outlined.Download)),
                )
                items.forEach { (tab, label, icons) ->
                    val isActive = tab == activeTab
                    val bgColor = if (isActive) c.accentOrangeSoft else Color.Transparent
                    val fgColor = if (isActive) {
                        if (c.isDark) Color(0xFFFFB596) else c.accentOrange
                    } else {
                        c.onSurfaceVariant
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(bgColor)
                            .clickable { onSelectTab(tab) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon(
                                imageVector = if (isActive) icons.first else icons.second,
                                contentDescription = label,
                                tint = fgColor,
                                modifier = Modifier.size(22.dp),
                            )
                            if (tab == AppTab.DOWNLOADS && downloadCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(c.primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (downloadCount > 9) "9+" else "$downloadCount",
                                        color = if (c.isDark) Color(0xFF00297A) else Color.White,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = label,
                            color = fgColor,
                            fontSize = 12.sp,
                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}
