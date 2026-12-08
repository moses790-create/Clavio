package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.OnNavySecondary
import com.example.ui.theme.SparkWhite

/**
 * Official Clavio lowercase coral-orange wordmark with the three white spark rays above "i".
 */
@Composable
fun ClavioOfficialWordmark(
    height: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(id = R.drawable.img_clavio_wordmark),
        contentDescription = "Clavio logo",
        contentScale = ContentScale.FillHeight,
        modifier = modifier.height(height)
    )
}

/**
 * Compact square badge using the official Clavio logo artwork.
 */
@Composable
fun ClavioLogoMark(
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(size * 0.26f),
        color = Color(0xFF0C1B30),
        border = BorderStroke(1.dp, NavyOutline)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_clavio_badge),
            contentDescription = "Clavio app icon",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(size * 0.26f))
        )
    }
}

/**
 * Compact header brand for TopAppBar, Profile Header, and Navigation Rail.
 */
@Composable
fun ClavioWordmark(
    wordmarkHeight: Dp = 26.dp,
    showBadge: Boolean = false,
    badgeSize: Dp = 32.dp,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showBadge) {
            ClavioLogoMark(size = badgeSize)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            ClavioOfficialWordmark(height = wordmarkHeight)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = OnNavySecondary
                )
            }
        }
    }
}

/**
 * Prominent centered brand lockup for Splash, Onboarding, and Login screens.
 */
@Composable
fun ClavioCenteredBrandLockup(
    wordmarkHeight: Dp = 56.dp,
    subtitle: String = "AI Study Companion",
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ClavioOfficialWordmark(height = wordmarkHeight)
        Text(
            text = subtitle,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
            color = SparkWhite.copy(alpha = 0.88f)
        )
    }
}
