package com.edushare.core.ui.components

import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlin.math.abs

/**
 * 一次甩动只翻一页的 FlingBehavior。
 *
 * 忽略惯性速度的大小，只取方向：无论滑动力度多大，一次手势只前进/后退一张，
 * 然后精确停在整张的对齐位置（不会停在两张之间，也不会连滑多张）。
 * 用于图片轮播，解决 rememberSnapFlingBehavior 在高速下连续滑过多张的问题。
 *
 * 前提：LazyRow 的 item 等宽且无 spacing（ fillParentMaxWidth 场景满足）。
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun singlePageFlingBehavior(state: LazyListState): FlingBehavior = object : FlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        if (initialVelocity == 0f) return 0f
        val first = state.layoutInfo.visibleItemsInfo.firstOrNull() ?: return 0f
        val itemWidth = first.size.toFloat()
        if (itemWidth <= 0f) return 0f

        val firstIndex = first.index
        val offset = state.firstVisibleItemScrollOffset.toFloat()

        // 目标 item：只跨一张。
        // 速度 > 0（手指向左甩，看下一张）→ 前进一张；
        // 速度 < 0（手指向右甩，看上一张）→ 若已滑过半张则回到本张开头，否则退一张。
        val targetIndex = if (initialVelocity > 0f) {
            (firstIndex + 1).coerceAtMost(state.layoutInfo.totalItemsCount - 1)
        } else {
            if (offset > itemWidth / 2f) firstIndex else (firstIndex - 1).coerceAtLeast(0)
        }

        // 目标是让 targetIndex 对齐到起点：绝对偏移 = targetIndex * itemWidth
        // 当前绝对偏移 = firstIndex * itemWidth + offset
        val targetDelta = targetIndex * itemWidth - (firstIndex * itemWidth + offset)

        var remaining = targetDelta
        var guard = 0
        while (abs(remaining) > 1f && guard < 64) {
            val consumed = scrollBy(remaining)
            if (consumed == 0f) break
            remaining -= consumed
            guard++
        }
        // 吃掉全部惯性，防止 LazyRow 继续按速度滑多张
        return 0f
    }
}

@Composable
fun rememberSinglePageFlingBehavior(state: LazyListState): FlingBehavior =
    remember(state) { singlePageFlingBehavior(state) }
