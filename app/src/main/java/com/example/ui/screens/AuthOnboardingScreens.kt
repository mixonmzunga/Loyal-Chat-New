package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.backend.firebase.OtpStatus
import com.example.backend.firebase.PhoneVerificationState
import com.example.data.MockDataRepository
import com.example.model.CountryCode
import com.example.ui.components.GradientButton
import com.example.ui.components.LoyalChatLogo
import com.example.ui.components.LoyalChatWordmark
import com.example.ui.components.LoyalErrorBanner
import com.example.ui.components.LoyalSetupNoticeBanner
import com.example.ui.components.ProfileAvatar
import com.example.ui.theme.BorderBlue
import com.example.ui.theme.BrightBlue
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.LoyalChatWaveBackground
import com.example.ui.theme.PaleBlue
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SoftBlueTint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(
    onFinished: () -> Unit
) {
    LaunchedEffect(Unit) {
        delay(1700L)
        onFinished()
    }

    LoyalChatWaveBackground(isDarkHero = true) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .clickable(onClick = onFinished)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = PureWhite.copy(alpha = 0.85f),
                    shadowElevation = 10.dp,
                    modifier = Modifier.size(134.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        LoyalChatLogo(size = 96.dp, useWhiteBorder = true)
                    }
                }

                Spacer(Modifier.height(24.dp))

                LoyalChatWordmark(fontSize = 38.sp)

                Spacer(Modifier.height(10.dp))

                Text(
                    text = "Connect. Share. Grow Together.",
                    style = MaterialTheme.typography.titleMedium,
                    color = DeepNavy.copy(alpha = 0.82f),
                    textAlign = TextAlign.Center
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 36.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(24.dp)
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(PureWhite)
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(PureWhite.copy(alpha = 0.55f))
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(PureWhite.copy(alpha = 0.55f))
                )
            }
        }
    }
}

private data class OnboardingPageData(
    val leadingTitle: String,
    val highlightedTitle: String,
    val description: String,
    val ctaLabel: String,
    val twoDashBurst: Boolean = false
)

@Composable
fun OnboardingScreen(
    onComplete: () -> Unit,
    onSignInClick: () -> Unit
) {
    val pages = remember {
        listOf(
            OnboardingPageData(
                leadingTitle = "Big\nConnections\n",
                highlightedTitle = "Start Here",
                description = "Chat, call and share with friends,\nfamily and your community.",
                ctaLabel = "Let's Get Started",
                twoDashBurst = true
            ),
            OnboardingPageData(
                leadingTitle = "Chat, Share\nand ",
                highlightedTitle = "Connect",
                description = "Enjoy conversations, share photos\nand create meaningful connections.",
                ctaLabel = "Next"
            ),
            OnboardingPageData(
                leadingTitle = "Stay Close\nWith ",
                highlightedTitle = "Live Calls",
                description = "Make crystal-clear voice and HD video\ncalls with anyone, anywhere.",
                ctaLabel = "Next"
            ),
            OnboardingPageData(
                leadingTitle = "Discover What's\n",
                highlightedTitle = "Happening",
                description = "Follow people, discover interesting\nstories and share your latest updates.",
                ctaLabel = "Get Started"
            )
        )
    }

    val pagerState = rememberPagerState(pageCount = { pages.size })
    val coroutineScope = rememberCoroutineScope()

    LoyalChatWaveBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .widthIn(max = 540.dp)
                .align(Alignment.Center)
                .padding(horizontal = 22.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Header: LoyalChat logo + wordmark on left, Skip on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LoyalChatLogo(size = 42.dp)
                    Spacer(Modifier.width(10.dp))
                    LoyalChatWordmark(fontSize = 22.sp)
                }
                TextButton(
                    onClick = onComplete,
                    modifier = Modifier.testTag("onboarding_skip_button")
                ) {
                    Text(
                        text = "Skip",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = PrimaryBlue
                    )
                }
            }

            // Swipeable Pager matching exact design sheets
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { pageIndex ->
                val page = pages[pageIndex]
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 8.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    // Left-aligned bold 2-tone display headline + burst rays on the right
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(
                                    SpanStyle(
                                        color = DeepNavy,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                ) {
                                    append(page.leadingTitle)
                                }
                                withStyle(
                                    SpanStyle(
                                        color = PrimaryBlue,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                ) {
                                    append(page.highlightedTitle)
                                }
                            },
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 34.sp,
                                lineHeight = 38.sp,
                                letterSpacing = (-0.7).sp
                            ),
                            modifier = Modifier.weight(1f)
                        )

                        BurstAccent(
                            color = PrimaryBlue,
                            twoDashes = page.twoDashBurst,
                            modifier = Modifier.padding(top = 12.dp, end = 6.dp)
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = page.description,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 15.sp,
                            lineHeight = 21.sp
                        ),
                        color = Color(0xFF475569)
                    )

                    Spacer(Modifier.height(8.dp))

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        when (pageIndex) {
                            0 -> OnboardingHeroBigConnections()
                            1 -> OnboardingHeroChatShareConnect()
                            2 -> OnboardingHeroLiveCalls()
                            else -> OnboardingHeroDiscoverHappening()
                        }
                    }
                }
            }

            // 4 circular page dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(pages.size) { idx ->
                    val active = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (active) PrimaryBlue else Color(0xFFCBD5E1))
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            val currentPage = pages[pagerState.currentPage]
            val isLast = pagerState.currentPage == pages.lastIndex

            // Full-width Pill Gradient CTA Button
            PillGradientButton(
                text = currentPage.ctaLabel,
                onClick = {
                    if (isLast) {
                        onComplete()
                    } else {
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        }
                    }
                },
                testTag = if (isLast) "get_started_button" else "onboarding_next_button",
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(bottom = 6.dp)
            ) {
                Text(
                    text = "Already have an account? ",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF475569)
                )
                Text(
                    text = "Sign In",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryBlue,
                    modifier = Modifier
                        .clickable(onClick = onSignInClick)
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                        .testTag("onboarding_signin_link")
                )
            }
        }
    }
}

@Composable
private fun PillGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val baseMod = if (testTag != null) modifier.testTag(testTag) else modifier
    Button(
        onClick = onClick,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
        contentPadding = PaddingValues(0.dp),
        modifier = baseMod
            .height(54.dp)
            .shadow(10.dp, CircleShape, ambientColor = PrimaryBlue, spotColor = PrimaryBlue)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.horizontalGradient(listOf(SkyBlue, PrimaryBlue)),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = text,
                    color = PureWhite,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = PureWhite,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun BurstAccent(
    color: Color,
    twoDashes: Boolean = false,
    flippedLeft: Boolean = false,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(34.dp)) {
        val w = size.width
        val h = size.height
        val strokeWidth = 4.5.dp.toPx()
        if (twoDashes) {
            if (flippedLeft) {
                drawLine(
                    color = color,
                    start = Offset(w * 0.25f, h * 0.2f),
                    end = Offset(w * 0.85f, h * 0.45f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = color,
                    start = Offset(w * 0.15f, h * 0.65f),
                    end = Offset(w * 0.72f, h * 0.85f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
            } else {
                drawLine(
                    color = color,
                    start = Offset(w * 0.45f, h * 0.12f),
                    end = Offset(w * 0.22f, h * 0.72f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = color,
                    start = Offset(w * 0.9f, h * 0.42f),
                    end = Offset(w * 0.48f, h * 0.88f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
            }
        } else {
            drawLine(
                color = color,
                start = Offset(w * 0.15f, h * 0.35f),
                end = Offset(w * 0.55f, h * 0.1f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
            drawLine(
                color = color,
                start = Offset(w * 0.22f, h * 0.58f),
                end = Offset(w * 0.88f, h * 0.52f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
            drawLine(
                color = color,
                start = Offset(w * 0.18f, h * 0.78f),
                end = Offset(w * 0.65f, h * 0.94f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun OrganicSkyBlobBackground(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val blobPath = Path().apply {
            moveTo(w * 0.12f, h * 0.38f)
            cubicTo(w * 0.04f, h * 0.14f, w * 0.44f, h * 0.08f, w * 0.68f, h * 0.16f)
            cubicTo(w * 0.96f, h * 0.24f, w * 0.98f, h * 0.65f, w * 0.82f, h * 0.85f)
            cubicTo(w * 0.64f, h * 1.02f, w * 0.20f, h * 0.98f, w * 0.08f, h * 0.76f)
            cubicTo(w * 0.01f, h * 0.62f, w * 0.16f, h * 0.50f, w * 0.12f, h * 0.38f)
            close()
        }
        drawPath(
            path = blobPath,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFBAE6FD), Color(0xFF7DD3FC), Color(0xFF93C5FD)),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
        )
    }
}

/**
 * Page 1 Hero: Exact visual extracted from LoyalChat_Connections_Splash_Screen_a98bdf84.png.
 */
@Composable
private fun OnboardingHeroBigConnections() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_hero_connections),
            contentDescription = "Happy LoyalChat user connecting on a call",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Page 2 Hero: Exact visual extracted from Screenshot_2026-11-30_235607_dacd4b5c.png.
 */
@Composable
private fun OnboardingHeroChatShareConnect() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_hero_chat_share),
            contentDescription = "Woman smiling while chatting and sharing photos on LoyalChat",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Page 3 Hero: Live Voice & HD Video calling showcase matching the exact sky-blue onboarding style.
 */
@Composable
private fun OnboardingHeroLiveCalls() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        OrganicSkyBlobBackground(
            modifier = Modifier.size(width = 330.dp, height = 290.dp)
        )

        // Sleek Navy Video & Voice Call Card
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = DeepNavy,
            shadowElevation = 14.dp,
            border = BorderStroke(4.dp, PureWhite),
            modifier = Modifier
                .size(width = 212.dp, height = 264.dp)
                .graphicsLayer { rotationZ = -2.5f }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF0F2954), Color(0xFF164182), Color(0xFF0A1D3E))
                        )
                    )
                    .padding(16.dp)
            ) {
                // Top HD Pill
                Surface(
                    shape = CircleShape,
                    color = PureWhite.copy(alpha = 0.14f),
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(SkyBlue)
                        )
                        Text(
                            text = "HD CALL • 04:18",
                            color = PureWhite,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Dual Caller Avatars + Soundwave
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy((-14).dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProfileAvatar(
                            name = "Sarah Johnson",
                            size = 64.dp,
                            isOnline = true
                        )
                        ProfileAvatar(
                            name = "Alex Thompson",
                            size = 64.dp,
                            isOnline = true
                        )
                    }
                    Text(
                        text = "Sarah & Alex",
                        color = PureWhite,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val barHeights = listOf(10.dp, 20.dp, 28.dp, 16.dp, 24.dp, 14.dp, 20.dp)
                        barHeights.forEach { barHeight ->
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(barHeight)
                                    .clip(CircleShape)
                                    .background(Brush.verticalGradient(listOf(SkyBlue, BrightBlue)))
                            )
                        }
                    }
                }

                // Bottom Call Action Row
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = PureWhite.copy(alpha = 0.16f),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Mic, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFEF4444),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Call, contentDescription = null, tint = PureWhite, modifier = Modifier.size(20.dp))
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = PureWhite.copy(alpha = 0.16f),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Videocam, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Floating Video icon badge (top-left)
        Surface(
            shape = CircleShape,
            color = PrimaryBlue,
            shadowElevation = 10.dp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 28.dp, top = 34.dp)
                .size(56.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(listOf(SkyBlue, PrimaryBlue))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Videocam, contentDescription = null, tint = PureWhite, modifier = Modifier.size(28.dp))
            }
        }

        // Floating Mic icon badge (bottom-right)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = PureWhite,
            shadowElevation = 10.dp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 24.dp, bottom = 36.dp)
                .size(54.dp)
                .graphicsLayer { rotationZ = 10f }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Mic, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(28.dp))
            }
        }
    }
}

/**
 * Page 4 Hero: Exact visual extracted from Screenshot_2026-11-30_235542_7846b296.png.
 */
@Composable
private fun OnboardingHeroDiscoverHappening() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_hero_discover),
            contentDescription = "Discover trending updates and news feed on LoyalChat",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun SignUpScreen(
    fullName: String,
    phoneNumber: String,
    selectedCountry: CountryCode,
    onFullNameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onCountrySelect: (CountryCode) -> Unit,
    onContinueClick: () -> Unit,
    onSignInLinkClick: () -> Unit,
    isBackendConfigured: Boolean = true,
    verificationState: PhoneVerificationState = PhoneVerificationState(),
    e164Preview: String = "",
    onClearError: () -> Unit = {}
) {
    var countryDropdownExpanded by remember { mutableStateOf(false) }
    var showLegalDialogTitle by remember { mutableStateOf<String?>(null) }
    val isSending = verificationState.status == OtpStatus.SENDING_CODE

    LoyalChatWaveBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LoyalChatLogo(size = 76.dp)
                Spacer(Modifier.height(10.dp))
                LoyalChatWordmark(fontSize = 28.sp)
                Spacer(Modifier.height(16.dp))

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = PureWhite.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, BorderBlue),
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Welcome to LoyalChat",
                            style = MaterialTheme.typography.headlineMedium,
                            color = DeepNavy,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Create your profile to start chatting and sharing",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SecondaryText,
                            textAlign = TextAlign.Center
                        )

                        if (!isBackendConfigured) {
                            Spacer(Modifier.height(12.dp))
                            LoyalSetupNoticeBanner(
                                message = "Supabase URL / publishable key is not configured yet in BuildConfig secrets."
                            )
                        }

                        if (!verificationState.errorMessage.isNullOrBlank()) {
                            Spacer(Modifier.height(12.dp))
                            LoyalErrorBanner(
                                message = verificationState.errorMessage,
                                onDismiss = onClearError
                            )
                        }

                        Spacer(Modifier.height(20.dp))

                        OutlinedTextField(
                            value = fullName,
                            onValueChange = {
                                if (verificationState.errorMessage != null) onClearError()
                                onFullNameChange(it)
                            },
                            label = { Text("Full Name") },
                            leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null, tint = PrimaryBlue) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PrimaryBlue,
                                unfocusedBorderColor = BorderBlue
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("signup_name_input")
                        )

                        Spacer(Modifier.height(14.dp))

                        // Country Selection
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = PaleBlue,
                                border = BorderStroke(1.dp, BorderBlue),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { countryDropdownExpanded = true }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = selectedCountry.flagEmoji, fontSize = 22.sp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Country / Region",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SecondaryText
                                        )
                                        Text(
                                            text = "${selectedCountry.name} (${selectedCountry.dialCode})",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = DeepNavy
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Filled.KeyboardArrowDown,
                                        contentDescription = "Select country",
                                        tint = PrimaryBlue
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = countryDropdownExpanded,
                                onDismissRequest = { countryDropdownExpanded = false }
                            ) {
                                MockDataRepository.countries.forEach { country ->
                                    DropdownMenuItem(
                                        text = {
                                            Text("${country.flagEmoji}  ${country.name} (${country.dialCode})")
                                        },
                                        onClick = {
                                            onCountrySelect(country)
                                            countryDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = SoftBlueTint,
                                border = BorderStroke(1.dp, BorderBlue),
                                modifier = Modifier.height(56.dp)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = selectedCountry.dialCode,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PrimaryBlue
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = phoneNumber,
                                onValueChange = {
                                    if (verificationState.errorMessage != null) onClearError()
                                    onPhoneChange(it)
                                },
                                label = { Text("Phone Number") },
                                leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null, tint = PrimaryBlue) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = PrimaryBlue,
                                    unfocusedBorderColor = BorderBlue
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("signup_phone_input")
                            )
                        }

                        if (phoneNumber.isNotBlank() && e164Preview.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "SMS verification will be sent to $e164Preview",
                                style = MaterialTheme.typography.labelSmall,
                                color = PrimaryBlue,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(Modifier.height(20.dp))

                        GradientButton(
                            text = if (isSending) "Sending Code..." else "Continue",
                            enabled = !isSending,
                            onClick = onContinueClick,
                            testTag = "signup_continue_button",
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(Modifier.height(14.dp))

                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "By continuing, you agree to ",
                                style = MaterialTheme.typography.bodySmall,
                                color = SecondaryText
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Terms of Service",
                                style = MaterialTheme.typography.labelSmall,
                                color = PrimaryBlue,
                                modifier = Modifier
                                    .clickable { showLegalDialogTitle = "Terms of Service" }
                                    .padding(4.dp)
                            )
                            Text(" and ", style = MaterialTheme.typography.bodySmall, color = SecondaryText)
                            Text(
                                text = "Privacy Policy",
                                style = MaterialTheme.typography.labelSmall,
                                color = PrimaryBlue,
                                modifier = Modifier
                                    .clickable { showLegalDialogTitle = "Privacy Policy" }
                                    .padding(4.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Already have an account? ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = DeepNavy
                    )
                    Text(
                        text = "Sign In",
                        style = MaterialTheme.typography.titleSmall,
                        color = PrimaryBlue,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable(onClick = onSignInLinkClick)
                            .padding(6.dp)
                            .testTag("go_to_signin_link")
                    )
                }
            }
        }
    }

    if (showLegalDialogTitle != null) {
        AlertDialog(
            onDismissRequest = { showLegalDialogTitle = null },
            title = { Text(showLegalDialogTitle ?: "") },
            text = {
                Text(
                    "LoyalChat is committed to respectful community conversations and transparent data stewardship. Phone verification is powered by Firebase Authentication and your profile, chats, and posts are protected by Supabase Row Level Security.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { showLegalDialogTitle = null }) {
                    Text("Close", color = PrimaryBlue)
                }
            }
        )
    }
}

@Composable
fun PhoneVerificationScreen(
    dialCode: String,
    phoneNumber: String,
    verificationState: PhoneVerificationState,
    onVerifyClick: (String) -> Unit,
    onResendClick: () -> Unit,
    onChangePhoneClick: () -> Unit,
    onClearError: () -> Unit,
    isSyncingWorkspace: Boolean = false
) {
    val otpDigits = remember { mutableStateListOf("", "", "", "", "", "") }
    val focusRequesters = remember { List(6) { FocusRequester() } }
    val code = otpDigits.joinToString("")
    val isVerifying = verificationState.status == OtpStatus.VERIFYING
    val isSyncingAfterVerify = verificationState.status == OtpStatus.VERIFIED && isSyncingWorkspace
    val isBusy = isVerifying || isSyncingAfterVerify
    val isSending = verificationState.status == OtpStatus.SENDING_CODE
    val countdown = verificationState.resendCountdownSeconds

    LoyalChatWaveBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            IconButton(
                onClick = onChangePhoneClick,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = DeepNavy)
            }

            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LoyalChatLogo(size = 82.dp)
                Spacer(Modifier.height(20.dp))

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = PureWhite.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, BorderBlue),
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Verify Your Phone Number",
                            style = MaterialTheme.typography.headlineMedium,
                            color = DeepNavy,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Enter the 6-digit SMS code sent to",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SecondaryText
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = verificationState.phoneE164.ifBlank { "$dialCode $phoneNumber" },
                            style = MaterialTheme.typography.titleMedium,
                            color = PrimaryBlue
                        )

                        if (!verificationState.errorMessage.isNullOrBlank()) {
                            Spacer(Modifier.height(12.dp))
                            LoyalErrorBanner(
                                message = verificationState.errorMessage,
                                onDismiss = onClearError
                            )
                        }

                        Spacer(Modifier.height(22.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 320.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            otpDigits.forEachIndexed { idx, digit ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = PaleBlue,
                                    border = BorderStroke(
                                        width = 1.5.dp,
                                        color = if (digit.isNotEmpty()) PrimaryBlue else BorderBlue
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(54.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        BasicTextField(
                                            value = digit,
                                            onValueChange = { input ->
                                                if (verificationState.errorMessage != null) onClearError()
                                                val digitsOnly = input.filter { it.isDigit() }
                                                if (digitsOnly.length > 1) {
                                                    digitsOnly.take(6).forEachIndexed { offset, ch ->
                                                        if (idx + offset < 6) {
                                                            otpDigits[idx + offset] = ch.toString()
                                                        }
                                                    }
                                                    val nextFocus = (idx + digitsOnly.length).coerceAtMost(5)
                                                    runCatching { focusRequesters[nextFocus].requestFocus() }
                                                } else {
                                                    otpDigits[idx] = digitsOnly
                                                    if (digitsOnly.isNotEmpty() && idx < 5) {
                                                        runCatching { focusRequesters[idx + 1].requestFocus() }
                                                    } else if (digitsOnly.isEmpty() && idx > 0) {
                                                        runCatching { focusRequesters[idx - 1].requestFocus() }
                                                    }
                                                }
                                            },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            textStyle = MaterialTheme.typography.headlineMedium.copy(
                                                color = DeepNavy,
                                                textAlign = TextAlign.Center
                                            ),
                                            cursorBrush = SolidColor(PrimaryBlue),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .focusRequester(focusRequesters[idx])
                                                .testTag("otp_digit_$idx")
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(18.dp))

                        val formattedTime = "00:" + countdown.toString().padStart(2, '0')
                        Text(
                            text = when {
                                isSending -> "Sending new code..."
                                countdown > 0 -> "Resend Code ($formattedTime)"
                                else -> "Resend Code"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (countdown > 0 || isSending) SecondaryText else PrimaryBlue,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = countdown == 0 && !isSending) { onResendClick() }
                                .padding(8.dp)
                        )

                        Spacer(Modifier.height(18.dp))

                        GradientButton(
                            text = when {
                                isSyncingAfterVerify -> "Signing In..."
                                isVerifying -> "Verifying..."
                                else -> "Verify"
                            },
                            enabled = code.length == 6 && !isBusy,
                            onClick = { onVerifyClick(code) },
                            testTag = "verify_otp_button",
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(Modifier.height(12.dp))

                        TextButton(onClick = onChangePhoneClick, enabled = !isBusy) {
                            Text(
                                text = "Change Phone Number",
                                style = MaterialTheme.typography.labelLarge,
                                color = SecondaryText
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SignInScreen(
    selectedCountry: CountryCode,
    phoneNumber: String,
    onCountrySelect: (CountryCode) -> Unit,
    onPhoneChange: (String) -> Unit,
    onContinueClick: () -> Unit,
    onSignUpLinkClick: () -> Unit,
    isBackendConfigured: Boolean = true,
    verificationState: PhoneVerificationState = PhoneVerificationState(),
    e164Preview: String = "",
    onClearError: () -> Unit = {}
) {
    var countryDropdownExpanded by remember { mutableStateOf(false) }
    var showForgotDialog by remember { mutableStateOf(false) }
    val isSending = verificationState.status == OtpStatus.SENDING_CODE

    LoyalChatWaveBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LoyalChatLogo(size = 80.dp)
                Spacer(Modifier.height(10.dp))
                LoyalChatWordmark(fontSize = 28.sp)
                Spacer(Modifier.height(18.dp))

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = PureWhite.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, BorderBlue),
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Welcome Back",
                            style = MaterialTheme.typography.headlineMedium,
                            color = DeepNavy
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Sign in with your verified phone number",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SecondaryText,
                            textAlign = TextAlign.Center
                        )

                        if (!isBackendConfigured) {
                            Spacer(Modifier.height(12.dp))
                            LoyalSetupNoticeBanner(
                                message = "Supabase URL / publishable key is not configured yet in BuildConfig secrets."
                            )
                        }

                        if (!verificationState.errorMessage.isNullOrBlank()) {
                            Spacer(Modifier.height(12.dp))
                            LoyalErrorBanner(
                                message = verificationState.errorMessage,
                                onDismiss = onClearError
                            )
                        }

                        Spacer(Modifier.height(22.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = SoftBlueTint,
                                    border = BorderStroke(1.dp, BorderBlue),
                                    modifier = Modifier
                                        .height(56.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { countryDropdownExpanded = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(selectedCountry.flagEmoji, fontSize = 18.sp)
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = selectedCountry.dialCode,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = PrimaryBlue
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = countryDropdownExpanded,
                                    onDismissRequest = { countryDropdownExpanded = false }
                                ) {
                                    MockDataRepository.countries.forEach { country ->
                                        DropdownMenuItem(
                                            text = { Text("${country.flagEmoji}  ${country.name} (${country.dialCode})") },
                                            onClick = {
                                                onCountrySelect(country)
                                                countryDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = phoneNumber,
                                onValueChange = {
                                    if (verificationState.errorMessage != null) onClearError()
                                    onPhoneChange(it)
                                },
                                label = { Text("Phone Number") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = PrimaryBlue,
                                    unfocusedBorderColor = BorderBlue
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("signin_phone_input")
                            )
                        }

                        if (phoneNumber.isNotBlank() && e164Preview.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Verification code will be sent to $e164Preview",
                                style = MaterialTheme.typography.labelSmall,
                                color = PrimaryBlue,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                            Text(
                                text = "Need Help Signing In?",
                                style = MaterialTheme.typography.labelMedium,
                                color = PrimaryBlue,
                                modifier = Modifier
                                    .clickable { showForgotDialog = true }
                                    .padding(4.dp)
                            )
                        }

                        Spacer(Modifier.height(18.dp))

                        GradientButton(
                            text = if (isSending) "Sending Code..." else "Continue",
                            enabled = !isSending,
                            onClick = onContinueClick,
                            testTag = "signin_continue_button",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "New to LoyalChat? ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = DeepNavy
                    )
                    Text(
                        text = "Sign Up",
                        style = MaterialTheme.typography.titleSmall,
                        color = PrimaryBlue,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable(onClick = onSignUpLinkClick)
                            .padding(6.dp)
                            .testTag("go_to_signup_link")
                    )
                }
            }
        }
    }

    if (showForgotDialog) {
        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            title = { Text("Phone Sign-In Help") },
            text = {
                Text(
                    "Enter the country code and mobile number linked to your LoyalChat account. We will send a 6-digit SMS code via Firebase Authentication. For test numbers configured in Firebase Console, enter your test phone number and configured OTP code.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { showForgotDialog = false }) {
                    Text("Got it", color = PrimaryBlue)
                }
            }
        )
    }
}

@Composable
fun CompleteProfileScreen(
    initialFullName: String,
    phoneE164: String,
    isSaving: Boolean,
    isUsernameAvailable: Boolean?,
    onUsernameChangeCheck: (String) -> Unit,
    onSaveProfile: (fullName: String, username: String, bio: String, location: String) -> Unit
) {
    var fullName by remember(initialFullName) { mutableStateOf(initialFullName) }
    var username by remember {
        mutableStateOf(
            initialFullName.lowercase().replace(" ", "_").filter { it.isLetterOrDigit() || it == '_' }
                .take(20)
        )
    }
    var location by remember { mutableStateOf("Malawi") }
    var bio by remember { mutableStateOf("Hey there! I am using LoyalChat.") }

    LoyalChatWaveBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LoyalChatLogo(size = 70.dp)
                Spacer(Modifier.height(10.dp))
                LoyalChatWordmark(fontSize = 26.sp)
                Spacer(Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = PureWhite.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, BorderBlue),
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Complete Your Profile",
                            style = MaterialTheme.typography.headlineMedium,
                            color = DeepNavy,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Verified phone: $phoneE164",
                            style = MaterialTheme.typography.bodySmall,
                            color = PrimaryBlue
                        )

                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text("Full Name") },
                            leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null, tint = PrimaryBlue) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = PrimaryBlue, unfocusedBorderColor = BorderBlue),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = username,
                            onValueChange = {
                                username = it
                                onUsernameChangeCheck(it)
                            },
                            label = { Text("Username") },
                            leadingIcon = { Icon(Icons.Filled.AlternateEmail, contentDescription = null, tint = PrimaryBlue) },
                            supportingText = {
                                when (isUsernameAvailable) {
                                    true -> Text("Username is available", color = PrimaryBlue)
                                    false -> Text("Username is already taken", color = MaterialTheme.colorScheme.error)
                                    null -> Text("Letters, numbers, and underscores only")
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = PrimaryBlue, unfocusedBorderColor = BorderBlue),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = location,
                            onValueChange = { location = it },
                            label = { Text("Location") },
                            leadingIcon = { Icon(Icons.Filled.LocationOn, contentDescription = null, tint = PrimaryBlue) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = PrimaryBlue, unfocusedBorderColor = BorderBlue),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = bio,
                            onValueChange = { bio = it },
                            label = { Text("Bio") },
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = PrimaryBlue, unfocusedBorderColor = BorderBlue),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(Modifier.height(6.dp))

                        GradientButton(
                            text = if (isSaving) "Saving Profile..." else "Finish Setup",
                            enabled = !isSaving && fullName.trim().length >= 2 && username.trim().length >= 3,
                            onClick = { onSaveProfile(fullName, username, bio, location) },
                            testTag = "complete_profile_save_button",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

