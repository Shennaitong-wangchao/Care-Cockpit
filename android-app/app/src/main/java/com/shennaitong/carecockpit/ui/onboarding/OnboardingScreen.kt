package com.shennaitong.carecockpit.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shennaitong.carecockpit.R

/**
 * 启动引导，对应 iOS OnboardingView。
 * 三页医疗边界说明的分页轮播 + 底部「我理解并开始使用」按钮。
 * 接受后回调 onAccept（宿主负责写 AppSettings.hasAcceptedDisclaimer=true），本屏不持有状态。
 */
@Composable
fun OnboardingScreen(
    onAccept: () -> Unit,
    modifier: Modifier = Modifier
) {
    // 三页内容，文案外置 strings.xml（X5 双语）。
    val pages = listOf(
        OnboardingPageData(
            icon = Icons.Filled.Favorite,
            title = stringResource(R.string.onboarding_purpose_title),
            message = stringResource(R.string.onboarding_purpose_message)
        ),
        OnboardingPageData(
            icon = Icons.Filled.MedicalServices,
            title = stringResource(R.string.onboarding_boundary_title),
            message = stringResource(R.string.onboarding_boundary_message)
        ),
        OnboardingPageData(
            icon = Icons.Filled.Lock,
            title = stringResource(R.string.onboarding_privacy_title),
            message = stringResource(R.string.onboarding_privacy_message)
        ),
        OnboardingPageData(
            icon = Icons.Filled.Shield,
            title = stringResource(R.string.onboarding_emergency_title),
            message = stringResource(R.string.onboarding_emergency_message)
        )
    )

    val pagerState = rememberPagerState(pageCount = { pages.size })

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        // 分页轮播区，对应 iOS TabView(.page)。
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f)
        ) { pageIndex ->
            OnboardingPage(page = pages[pageIndex])
        }

        // 页码指示点，对应 iOS .page 自带的分页圆点。
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            repeat(pages.size) { index ->
                val selected = pagerState.currentPage == index
                Surface(
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                    },
                    shape = CircleShape,
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .size(8.dp)
                ) {}
            }
        }

        // 主操作按钮，接受免责声明。
        Button(
            onClick = onAccept,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = stringResource(R.string.onboarding_accept),
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

// 单页数据载体。
private data class OnboardingPageData(
    val icon: ImageVector,
    val title: String,
    val message: String
)

// 单页布局，对应 iOS 私有 OnboardingPage：居中图标 + 大标题 + 说明文案。
@Composable
private fun OnboardingPage(page: OnboardingPageData) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = page.icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .clearAndSetSemantics { }
        )
        Text(
            text = page.title,
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(top = 22.dp)
                .semantics { heading() }
        )
        Text(
            text = page.message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 22.dp, start = 28.dp, end = 28.dp)
        )
    }
}
