// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.popup

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.util.AttributeSet
import android.util.Log
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.unbolt.home.data.wallpaper.Wallpaper
import com.unbolt.home.data.wallpaper.model.WallpaperViewModel
import com.unbolt.home.launcher
import com.unbolt.home.util.BitmapReusePool
import com.unbolt.home.util.decodeSampledBitmapFromFile
import com.unbolt.home.util.observeOnce
import com.unbolt.home.views.component.IconFrame
import com.unbolt.home.launcher.R
import com.unbolt.home.launcher.util.Themes
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class WallpaperCarouselView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr) {

    private val launcher = context.launcher
    private val viewModel = WallpaperViewModel(launcher.application)
    private val deviceProfile = launcher.deviceProfile
    private var currentItemIndex = 0
    private val iconFrame = IconFrame(context).apply {
        setIcon(R.drawable.ic_tick)
        setBackgroundWithRadius(Themes.getColorAccent(context), 100F)
    }
    private val loadingView = ProgressBar(context).apply { isIndeterminate = true }
    private val viewScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Reuses the previous full-size wallpaper buffer for the next one (see [BitmapReusePool]). */
    private val wallpaperPool = BitmapReusePool(maxBytes = 16 * 1024 * 1024)

    init {
        orientation = HORIZONTAL
        addView(loadingView)
        observeWallpapers()
    }

    private fun observeWallpapers() {
        viewModel.wallpapers.observeOnce(context as LifecycleOwner) { wallpapers ->
            visibility = if (wallpapers.isEmpty()) GONE else VISIBLE
            loadingView.visibility = if (wallpapers.isEmpty()) GONE else VISIBLE
            if (wallpapers.isNotEmpty()) displayWallpapers(wallpapers)
        }
    }

    private fun displayWallpapers(wallpapers: List<Wallpaper>) {
        removeAllViews()
        val totalWidth = calculateTotalWidth()
        val firstItemWidth = totalWidth * 0.4
        val itemWidth = calculateItemWidth(totalWidth, wallpapers.size, firstItemWidth)
        val margin = (totalWidth * 0.03).toInt()

        wallpapers.forEachIndexed { index, wallpaper ->
            val cardView = createCardView(index, firstItemWidth, itemWidth, margin, wallpaper)
            addView(cardView)
            loadWallpaperImage(wallpaper, cardView, index == currentItemIndex)
        }
        loadingView.visibility = GONE
    }

    private fun calculateTotalWidth(): Int {
        return width.takeIf { it > 0 }
            ?: (deviceProfile.deviceProperties.widthPx * if (deviceProfile.deviceProperties.isLandscape || deviceProfile.deviceProperties.isPhone) 0.5 else 0.8).toInt()
    }

    private fun calculateItemWidth(totalWidth: Int, itemCount: Int, firstItemWidth: Double): Double {
        val remainingWidth = totalWidth - firstItemWidth
        val marginBetweenItems = totalWidth * 0.03
        return (remainingWidth - (marginBetweenItems * (itemCount - 1))) / (itemCount - 1)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createCardView(
        index: Int,
        firstItemWidth: Double,
        itemWidth: Double,
        margin: Int,
        wallpaper: Wallpaper,
    ): CardView {
        return CardView(context).apply {
            radius = Themes.getDialogCornerRadius(context) / 2
            layoutParams = LayoutParams(
                if (index == currentItemIndex) firstItemWidth.toInt() else itemWidth.toInt(),
                LayoutParams.MATCH_PARENT,
            ).apply { setMargins(if (index > 0) margin else 0, 0, 0, 0) }

            setOnTouchListener { _, _ ->
                if (index != currentItemIndex) {
                    animateWidthTransition(index, firstItemWidth, itemWidth)
                } else {
                    setWallpaper(wallpaper)
                }
                true
            }
        }
    }

    private fun loadWallpaperImage(wallpaper: Wallpaper, cardView: CardView, isCurrent: Boolean) {
        // Read view dimensions on the main thread before decoding off-thread.
        val reqWidth = cardView.layoutParams?.width ?: 0
        val reqHeight = height.takeIf { it > 0 } ?: reqWidth
        viewScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                decodeSampledWallpaper(wallpaper.imagePath, reqWidth, reqHeight)
            }
            addImageView(cardView, bitmap, isCurrent)
        }
    }

    /**
     * Decode a carousel thumbnail at roughly the size it is shown at.
     *
     * A wallpaper is full-resolution (1856 x 2160 and up -> 16 MB as ARGB_8888), so there is no
     * path here that decodes it whole: when the view has not been measured yet the decode is
     * bounded by [PREVIEW_MAX_PX] instead of falling back to the source size.
     */
    private fun decodeSampledWallpaper(path: String, reqWidth: Int, reqHeight: Int): Bitmap? {
        val file = File(path).takeIf { it.exists() } ?: return null
        val width = if (reqWidth > 0) reqWidth else PREVIEW_MAX_PX
        val height = if (reqHeight > 0) reqHeight else PREVIEW_MAX_PX
        return decodeSampledBitmapFromFile(file.path, width, height, opaque = false)
    }

    private fun addImageView(cardView: CardView, bitmap: Bitmap?, isCurrent: Boolean) {
        val imageView = ImageView(context).apply {
            setImageDrawable(ContextCompat.getDrawable(context, R.drawable.ic_deepshortcut_placeholder))
            scaleType = ImageView.ScaleType.CENTER_CROP
            alpha = 0f
        }
        cardView.addView(imageView)
        if (bitmap != null) {
            imageView.setImageBitmap(bitmap)
            imageView.animate().alpha(1f).setDuration(200L).withEndAction {
                if (isCurrent) addIconFrameToCenter(cardView)
            }.start()
        }
    }

    private fun setWallpaper(wallpaper: Wallpaper) {
        val currentCardView = getChildAt(currentItemIndex) as CardView
        val spinner = createLoadingSpinner()

        currentCardView.removeView(iconFrame)
        currentCardView.addView(spinner)

        CoroutineScope(Dispatchers.IO).launch {
            // Decode on IO, sampled to the display size and opaque (no alpha in a wallpaper),
            // so a 1856 x 2160 source costs ~8 MB instead of ~16 MB, and reuse the previous
            // buffer instead of allocating a new one on every pick.
            var bitmap: Bitmap? = null
            try {
                val dm = resources.displayMetrics
                bitmap = decodeSampledBitmapFromFile(
                    wallpaper.imagePath,
                    dm.widthPixels.coerceAtLeast(1),
                    dm.heightPixels.coerceAtLeast(1),
                    opaque = true,
                    pool = wallpaperPool,
                )
                if (bitmap == null) {
                    Log.e("WallpaperCarouselView", "Failed to set wallpaper: decode returned null")
                } else {
                    WallpaperManager.getInstance(context).setBitmap(
                        bitmap,
                        null,
                        true,
                        WallpaperManager.FLAG_SYSTEM,
                    )
                    viewModel.updateWallpaperRank(wallpaper)
                }
            } catch (e: Exception) {
                Log.e("WallpaperCarouselView", "Failed to set wallpaper: ${e.message}")
            } finally {
                // setBitmap has copied the pixels by the time it returns, so the buffer is free
                // to be reused for the next wallpaper.
                wallpaperPool.put(bitmap)
                withContext(Dispatchers.Main) {
                    currentCardView.removeView(spinner)
                    addIconFrameToCenter(currentCardView)
                }
            }
        }
    }

    private fun createLoadingSpinner() = ProgressBar(context).apply {
        isIndeterminate = true
        layoutParams = FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.CENTER
        }
    }

    private fun addIconFrameToCenter(cardView: CardView? = getChildAt(currentItemIndex) as CardView) {
        (iconFrame.parent as? ViewGroup)?.removeView(iconFrame)
        cardView?.addView(
            iconFrame,
            FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.CENTER
            },
        )
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        viewScope.cancel()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        viewModel.wallpapers.value?.let { displayWallpapers(it) }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(
            MeasureSpec.makeMeasureSpec(calculateTotalWidth(), MeasureSpec.EXACTLY),
            heightMeasureSpec,
        )
    }

    private fun animateWidthTransition(newIndex: Int, firstItemWidth: Double, itemWidth: Double) {
        currentItemIndex = newIndex
        for (i in 0 until childCount) {
            (getChildAt(i) as? CardView)?.let { cardView ->
                val targetWidth = if (i == currentItemIndex) firstItemWidth.toInt() else itemWidth.toInt()
                if (cardView.layoutParams.width != targetWidth) {
                    ValueAnimator.ofInt(cardView.layoutParams.width, targetWidth).apply {
                        duration = 300L
                        addUpdateListener {
                            cardView.layoutParams.width = it.animatedValue as Int
                            cardView.requestLayout()
                        }
                        start()
                    }
                }
                if (i == currentItemIndex) addIconFrameToCenter(cardView)
            }
        }
    }

    private companion object {
        /** Upper bound for a thumbnail decode made before this view has been measured. */
        const val PREVIEW_MAX_PX = 1080
    }
}
