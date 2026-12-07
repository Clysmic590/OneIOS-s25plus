package com.fahadali.oneos.ui

import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.ImageView
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.Typeface
import com.fahadali.oneos.BuildConfig
import com.fahadali.oneos.R
import dev.oneuiproject.oneui.widget.CardItemView

/** Figma's grouped pre-boot cards, built from the existing SESL components. */
internal object PrebootCards {
    // Use the Settings category holder with SESL's internal adapter API.
    @android.annotation.SuppressLint("RestrictedApi")
    fun section(parent: LinearLayout, title: String? = null, gap: Boolean = parent.childCount > 0): LinearLayout {
        val ctx = parent.context
        if (BuildConfig.APPLICATION_ID.endsWith(".oneios")) {
            if (title != null) parent.addView(TextView(ctx).apply {
                text = title.uppercase()
                textSize = 12f
                letterSpacing = 0.055f
                setTextColor(ctx.getColor(R.color.preboot_secondary))
                setPadding(dp(this, 14), dp(this, 24), dp(this, 12), dp(this, 9))
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            })
            return LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                background = ctx.getDrawable(R.drawable.oneos_card_bg)
                clipToOutline = true
                parent.addView(this, LinearLayout.LayoutParams(-1, -2).apply {
                    if (title == null && gap) topMargin = dp(parent, 18)
                })
            }
        }
        if (title != null) {
            // Bind the actual SESL9 PreferenceCategory through its native adapter,
            // exactly as Settings does, including theme, padding and accessibility.
            val theme = android.util.TypedValue()
            ctx.theme.resolveAttribute(androidx.preference.R.attr.preferenceTheme, theme, true)
            val themed = androidx.appcompat.view.ContextThemeWrapper(ctx,
                theme.resourceId.takeIf { it != 0 } ?: androidx.preference.R.style.PreferenceThemeOverlay)
            val screen = androidx.preference.PreferenceManager(themed).createPreferenceScreen(themed)
            screen.addPreference(androidx.preference.PreferenceCategory(themed).apply { this.title = title })
            val adapter = androidx.preference.PreferenceGroupAdapter(screen)
            val holder = adapter.onCreateViewHolder(parent, adapter.getItemViewType(0))
            adapter.onBindViewHolder(holder, 0)
            parent.addView(holder.itemView, LinearLayout.LayoutParams(-1, -2))
        }
        return Cards.section(parent, null, rows = true, gapAbove = false).apply {
            setBackgroundColor(ctx.getColor(R.color.preboot_card))
            if (title == null && gap) (layoutParams as ViewGroup.MarginLayoutParams).topMargin = dp(this, 20)
        }
    }
    /** Compact status line used by the OneiOS manager's first group. */
    fun statusRow(card: LinearLayout, title: CharSequence, value: CharSequence, icon: Int, iconColor: Int): View {
        val ctx = card.context
        if (card.childCount > 0) card.addView(View(ctx).apply {
            setBackgroundColor(ctx.getColor(R.color.oneios_row_separator))
        }, LinearLayout.LayoutParams(-1, dp(card, 1)).apply { marginStart = dp(card, 60) })

        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            minimumHeight = dp(this, 66)
            setPadding(dp(this, 16), dp(this, 10), dp(this, 16), dp(this, 10))
        }
        row.addView(ImageView(ctx).apply {
            setImageResource(icon)
            imageTintList = ColorStateList.valueOf(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(iconColor)
                cornerRadius = dp(row, 10).toFloat()
            }
            setPadding(dp(this, 7), dp(this, 7), dp(this, 7), dp(this, 7))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(dp(row, 34), dp(row, 34)).apply { marginEnd = dp(row, 12) })
        row.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(ctx).apply {
                text = title
                textSize = 16f
                setTextColor(ctx.getColor(R.color.oneios_check_title))
                setSingleLine(true)
                ellipsize = android.text.TextUtils.TruncateAt.END
            })
            addView(TextView(ctx).apply {
                text = value
                textSize = 13f
                setTextColor(ctx.getColor(R.color.preboot_secondary))
                setSingleLine(true)
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(0, dp(this, 2), 0, 0)
            })
        }, LinearLayout.LayoutParams(0, -2, 1f))
        card.addView(row, LinearLayout.LayoutParams(-1, -2))
        return row
    }
    fun row(card: LinearLayout, title: CharSequence, summary: CharSequence? = null, chevron: Boolean = false,
        enabled: Boolean = true, icon: Int = 0, onClick: ((View) -> Unit)? = null): View {
        if (BuildConfig.APPLICATION_ID.endsWith(".oneios")) {
            val ctx = card.context
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(dp(this, 16), dp(this, 12), dp(this, 16), dp(this, 12))
                minimumHeight = dp(this, if (summary.isNullOrBlank()) 52 else 72)
                isEnabled = enabled
                isClickable = enabled && onClick != null
                isFocusable = isClickable
                if (isClickable) setOnClickListener { onClick?.invoke(this) }
            }
            val texts = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            if (icon != 0) row.addView(ImageView(ctx).apply {
                setImageResource(icon)
                imageTintList = ColorStateList.valueOf(Color.WHITE)
                background = GradientDrawable().apply {
                    setColor(0xFF007AFF.toInt())
                    cornerRadius = dp(row, 8).toFloat()
                }
                setPadding(dp(this, 7), dp(this, 7), dp(this, 7), dp(this, 7))
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, LinearLayout.LayoutParams(dp(row, 32), dp(row, 32)).apply { marginEnd = dp(row, 12) })
            texts.addView(TextView(ctx).apply {
                text = title
                textSize = 17f
                setTextColor(ctx.getColor(R.color.oneios_check_title))
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            })
            if (!summary.isNullOrBlank()) texts.addView(TextView(ctx).apply {
                text = summary
                textSize = 14f
                setTextColor(ctx.getColor(R.color.preboot_secondary))
                setPadding(0, dp(this, 3), 0, 0)
            })
            row.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
            if (chevron) row.addView(TextView(ctx).apply {
                text = "›"
                textSize = 27f
                setTextColor(ctx.getColor(R.color.preboot_secondary))
                setPadding(dp(this, 10), 0, 0, 0)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            })
            if (card.childCount > 0) card.addView(View(ctx).apply {
                setBackgroundColor(ctx.getColor(R.color.oneios_row_separator))
            }, LinearLayout.LayoutParams(-1, dp(card, 1)).apply { marginStart = dp(card, 16) })
            card.addView(row, LinearLayout.LayoutParams(-1, -2))
            return row
        }
        return Cards.row(card, 0, title, summary, onClick).also { view ->
            val item = view as CardItemView
            item.minimumHeight = dp(view, if (summary.isNullOrBlank()) 52 else 73)
            item.getTitleView().textSize = 18f
            item.getSummaryView().apply { textSize = 14f; setTextColor(context.getColor(R.color.preboot_secondary)) }
            view.isEnabled = enabled
            if (chevron) Cards.setRowEnd(view, dev.oneuiproject.oneui.R.drawable.ic_oui_keyboard_arrow_right)
        }
    }
    fun dp(view: View, value: Int): Int = (value * view.resources.displayMetrics.density + .5f).toInt()
}
