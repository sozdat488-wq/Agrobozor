package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AgroCategory
import com.example.data.model.AgroProduct
import com.example.ui.components.AgroProductCard
import com.example.ui.components.Product3DVisual
import com.example.ui.components.Tactile3DCard
import com.example.ui.components.formatSum
import com.example.ui.theme.AgroCoral
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroEmeraldDark
import com.example.ui.theme.AgroGold
import com.example.ui.theme.AgroGoldSoft
import com.example.ui.viewmodel.AgroUiState

@Composable
fun HomeScreen(
    uiState: AgroUiState,
    onRegionClick: () -> Unit,
    onSearchClick: () -> Unit,
    onSelectCategory: (AgroCategory) -> Unit,
    onOpenCatalogWithCategory: (AgroCategory) -> Unit,
    onProductClick: (String) -> Unit,
    onAddToCart: (String) -> Unit,
    onIncrementCart: (String) -> Unit,
    onDecrementCart: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val homeProducts = if (uiState.selectedCategory == AgroCategory.ALL) {
        uiState.allProducts
    } else {
        uiState.allProducts.filter { it.category == uiState.selectedCategory }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columns = when {
            maxWidth >= 900.dp -> 4
            maxWidth >= 600.dp -> 3
            else -> 2
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = 8.dp,
                bottom = 24.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Top Header: Brand & Location Pill
            item(span = { GridItemSpan(columns) }) {
                HomeTopHeader(
                    region = uiState.profile.region,
                    onRegionClick = onRegionClick
                )
            }

            // Uzum-style Pill Search Trigger
            item(span = { GridItemSpan(columns) }) {
                Surface(
                    onClick = onSearchClick,
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("home_search_bar")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Qidirish",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Urug', o'g'it, texnika qidirish...",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "AGRO10",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // 3D Isometric Hero Banner
            item(span = { GridItemSpan(columns) }) {
                Hero3DBanner(
                    onExploreClick = { onOpenCatalogWithCategory(AgroCategory.ALL) }
                )
            }

            // 3D Floating Category Squircles
            item(span = { GridItemSpan(columns) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "AgroVet bo'limlar",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(AgroCategory.entries) { category ->
                            Category3DChip(
                                category = category,
                                selected = uiState.selectedCategory == category,
                                onClick = { onSelectCategory(category) }
                            )
                        }
                    }
                }
            }

            // Flash Deals Shelf ("Kun taklifi")
            if (uiState.flashDeals.isNotEmpty() && uiState.selectedCategory == AgroCategory.ALL) {
                item(span = { GridItemSpan(columns) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val flashPulse = rememberInfiniteTransition(label = "flash_bolt_pulse")
                                val boltScale by flashPulse.animateFloat(
                                    initialValue = 1.0f,
                                    targetValue = 1.16f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(900, easing = FastOutSlowInEasing),
                                        repeatMode = RepeatMode.Reverse
                                    ),
                                    label = "bolt_scale"
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = AgroCoral,
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = boltScale
                                        scaleY = boltScale
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Bolt,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier
                                            .padding(5.dp)
                                            .size(16.dp)
                                    )
                                }
                                Text(
                                    text = "Kun taklifi",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = AgroGoldSoft
                            ) {
                                Text(
                                    text = "Chegirmalar -40% gacha",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF92400E),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(uiState.flashDeals, key = { "flash_${it.id}" }) { deal ->
                                FlashDeal3DCard(
                                    product = deal,
                                    onClick = { onProductClick(deal.id) },
                                    onAddClick = { onAddToCart(deal.id) }
                                )
                            }
                        }
                    }
                }
            }

            // Section Title
            item(span = { GridItemSpan(columns) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (uiState.selectedCategory == AgroCategory.ALL) {
                            "Siz uchun tanlangan"
                        } else {
                            uiState.selectedCategory.title
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${homeProducts.size} ta mahsulot",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Adaptive Uzum-Style Product Grid
            items(homeProducts, key = { it.id }) { product ->
                AgroProductCard(
                    product = product,
                    cartQuantity = uiState.cartQuantityMap[product.id] ?: 0,
                    isFavorite = product.id in uiState.favoriteIds,
                    onProductClick = { onProductClick(product.id) },
                    onAddToCart = { onAddToCart(product.id) },
                    onIncrement = { onIncrementCart(product.id) },
                    onDecrement = { onDecrementCart(product.id) },
                    onToggleFavorite = { onToggleFavorite(product.id) },
                    modifier = Modifier.animateItem()
                )
            }
        }
    }
}

@Composable
private fun HomeTopHeader(
    region: String,
    onRegionClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(AgroEmerald, AgroEmeraldDark)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Eco,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = "AgroVetBozor",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onRegionClick)
                .padding(vertical = 4.dp, horizontal = 2.dp)
                .testTag("region_selector_btn")
        ) {
            Icon(
                imageVector = Icons.Filled.LocationOn,
                contentDescription = "Hudud",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = region,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Icon(
                imageVector = Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun Hero3DBanner(
    onExploreClick: () -> Unit
) {
    Tactile3DCard(
        onClick = onExploreClick,
        cornerRadius = 26.dp,
        elevation = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(198.dp)
            .testTag("hero_3d_banner")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = R.drawable.img_hero_agro_3d),
                contentDescription = "AgroBozor 3D Agro Banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Rich directional scrim so Uzbek copy is always crystal clear
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF052E16).copy(alpha = 0.90f),
                                Color(0xFF064E3B).copy(alpha = 0.65f),
                                Color.Transparent
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AgroGold
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocalShipping,
                            contentDescription = null,
                            tint = Color(0xFF281900),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "1 KUNDA YETKAZISH",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF281900),
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "AgroVet\nMega Yarmarka",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Elita urug'lar, vet dorilar va texnikaga -40%",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                }

                Button(
                    onClick = onExploreClick,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = AgroEmeraldDark
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text(
                        text = "Katalogni ochish",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@Composable
private fun Category3DChip(
    category: AgroCategory,
    selected: Boolean,
    onClick: () -> Unit
) {
    val icon: ImageVector = when (category) {
        AgroCategory.ALL -> Icons.Filled.Agriculture
        AgroCategory.VETERINARY -> Icons.Filled.MedicalServices
        AgroCategory.SEEDS -> Icons.Filled.Spa
        AgroCategory.FERTILIZERS -> Icons.Filled.Science
        AgroCategory.SAPLINGS -> Icons.Filled.Park
        AgroCategory.IRRIGATION -> Icons.Filled.WaterDrop
        AgroCategory.TOOLS -> Icons.Filled.Build
        AgroCategory.HARVEST -> Icons.Filled.Eco
    }

    Tactile3DCard(
        onClick = onClick,
        cornerRadius = 18.dp,
        elevation = if (selected) 8.dp else 3.dp,
        containerColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        modifier = Modifier.testTag("category_chip_${category.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (selected) Color.White.copy(alpha = 0.22f)
                        else category.softColor
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) Color.White else category.accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = category.shortTitle,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun FlashDeal3DCard(
    product: AgroProduct,
    onClick: () -> Unit,
    onAddClick: () -> Unit
) {
    Tactile3DCard(
        onClick = onClick,
        cornerRadius = 20.dp,
        elevation = 6.dp,
        modifier = Modifier
            .width(248.dp)
            .testTag("flash_deal_${product.id}")
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(modifier = Modifier.size(86.dp)) {
                Product3DVisual(
                    visualStyle = product.visualStyle,
                    accentColor = product.category.accentColor,
                    softColor = product.category.softColor,
                    contentDescription = product.name,
                    modifier = Modifier.fillMaxSize()
                )
                if (product.discountPercent > 0) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AgroCoral,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(4.dp)
                    ) {
                        Text(
                            text = "-${product.discountPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (product.oldPriceSum != null) {
                    Text(
                        text = formatSum(product.oldPriceSum),
                        style = MaterialTheme.typography.labelSmall.copy(
                            textDecoration = TextDecoration.LineThrough
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = formatSum(product.priceSum),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = AgroCoral
                )
                LinearProgressIndicator(
                    progress = { product.flashSoldPercent },
                    color = AgroCoral,
                    trackColor = AgroCoral.copy(alpha = 0.16f),
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                )
                Text(
                    text = "${(product.flashSoldPercent * 100).toInt()}% sotildi • Qoldi ${product.stockCount} ta",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
