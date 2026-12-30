package com.ag.sampleadsfirstflow.utils.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.ag.sampleadsfirstflow.R

class IndicatorView(context: Context, attrs: AttributeSet) : View(context, attrs) {
    private var indicatorCount = 5
    private var indicatorSpacing = 20f
    private var indicatorRadius = 20f
    private var indicatorActive = 0
    private var indicatorScale = 1
    private var paintDefault = Paint(Paint.ANTI_ALIAS_FLAG)
    private var paintActive = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        val typedArray =
            getContext().theme.obtainStyledAttributes(attrs, R.styleable.IndicatorView, 0, 0)
        try {
            indicatorCount = typedArray.getInteger(R.styleable.IndicatorView_max_count, indicatorCount)
            indicatorActive =
                typedArray.getInteger(R.styleable.IndicatorView_active_count, indicatorActive)
            indicatorSpacing =
                typedArray.getDimension(R.styleable.IndicatorView_spacing, indicatorSpacing)
            indicatorRadius = typedArray.getDimension(R.styleable.IndicatorView_radius, indicatorRadius)
            indicatorScale =
                typedArray.getInteger(R.styleable.IndicatorView_scale_value, indicatorScale)
            paintDefault.color = typedArray.getColor(
                R.styleable.IndicatorView_default_color,
                ContextCompat.getColor(getContext(), R.color.color_indicator_default)
            )
            paintActive.color = typedArray.getColor(
                R.styleable.IndicatorView_active_color,
                ContextCompat.getColor(getContext(), R.color.color_indicator_active)
            )
        } finally {
            typedArray.recycle()
        }
    }

    /** Dots in a row; the active one is stretched into a pill three dots wide. */
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val dot = height.toFloat()
        val isRtl = resources.configuration.layoutDirection == LAYOUT_DIRECTION_RTL
        var start = 0f
        for (i in 0 until indicatorCount) {
            val isActive = i == indicatorActive * indicatorScale
            val length = if (isActive) dot * ACTIVE_LENGTH else dot
            val left = if (isRtl) width - start - length else start
            canvas.drawRoundRect(left, 0f, left + length, dot, dot / 2, dot / 2, if (isActive) paintActive else paintDefault)
            start += length + indicatorSpacing
        }
    }

    fun setIndicatorMaxCount(count: Int) {
        this.indicatorCount = count
        invalidate()
    }

    fun setIndicatorActive(number: Int) {
        this.indicatorActive = number
        invalidate()
    }

    fun setIndicatorDefaultColor(color: Int) {
        this.paintDefault.color = color
        invalidate()
    }

    fun setIndicatorActiveColor(color: Int) {
        this.paintActive.color = color
        invalidate()
    }

    fun setIndicatorRadius(radius: Float) {
        this.indicatorRadius = radius
        invalidate()
    }

    fun setIndicatorScale(scale: Int) {
        this.indicatorScale = scale
        invalidate()
    }

    fun setIndicatorSpacing(spacing: Float) {
        this.indicatorSpacing = spacing
        invalidate()
    }

    private companion object {
        const val ACTIVE_LENGTH = 3
    }
}
