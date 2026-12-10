package com.fahadali.oneos.ui

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.widget.Toolbar
import androidx.appcompat.widget.PopupMenu
import androidx.appcompat.app.AlertDialog
import androidx.core.widget.NestedScrollView
import com.fahadali.oneos.R
import com.fahadali.oneos.BuildConfig
import com.fahadali.oneos.core.model.Level
import com.fahadali.oneos.core.model.OneiosFix
import com.fahadali.oneos.core.model.OneiosKind
import com.fahadali.oneos.core.model.OneiosReleases
import com.fahadali.oneos.core.model.OneiosSystem
import com.fahadali.oneos.core.root.OneiosFlow
import com.fahadali.oneos.session.OneiosJob
import com.fahadali.oneos.session.OneiosToolJob
import dev.oneuiproject.oneui.R as Icons

/**
 * iOS 27 (OneiOS)'s page (docs/oneios.md, "In the app"), as an Android system's page is
 * (EnvironmentActivity, the same activity_environment layout): the artwork, the state of the iOS
 * files on this phone as check tiles (the runtime and its check, the image set and its check, iOS's
 * data, the last check before the switch), the one thing that stops the switch in plain words with
 * its fix, the runtime's and the image set's own rows, the last session and its logs, the tools, and
 * one fixed button that does what comes next: Set up iOS 27, a fix, Back to One UI, or Switch to
 * iOS 27, which asks first (OneiosSwitchConfirm) and shows the way back before One UI closes.
 * Everything it does is a job of [OneiosJob], whose root verbs are the ones before the redesign.
 */
class OneiosActivity : EdgeToEdgeActivity() {
    private val approvalPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            OneiosJob.importApproval(this, uri).fold(
                onSuccess = { OneiosJob.refresh(this) },
                onFailure = { AlertDialog.Builder(this).setTitle("Approval not accepted").setMessage(it.message).setPositiveButton("OK", null).show() },
            )
        }
    }

    private fun chooseApproval() {
        try { approvalPicker.launch(arrayOf("text/plain", "application/octet-stream", "*/*")) }
        catch (_: android.content.ActivityNotFoundException) { Toast.makeText(this, R.string.fix_no_app, Toast.LENGTH_LONG).show() }
    }

    private lateinit var picker: OneiosPicker
    private lateinit var actionTextColors: ColorStateList
    private var unsubscribe: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        picker = OneiosPicker(this, savedInstanceState)
        val oneiosManager = BuildConfig.APPLICATION_ID.endsWith(".oneios")
        setContentView(if (oneiosManager) R.layout.activity_oneios_home else R.layout.activity_environment)
        actionTextColors = findViewById<Button>(R.id.environment_boot).textColors
        val nativeToolbar = findViewById<dev.oneuiproject.oneui.layout.ToolbarLayout>(R.id.environment_toolbar_layout)
        if (nativeToolbar != null) {
            applyEdgeToEdgeInsets(nativeToolbar, onNavigationBarInset = {})
            findViewById<View>(R.id.environment_window).setOnApplyWindowInsetsListener { _, insets ->
                val bottom = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()).bottom
                findViewById<View>(R.id.environment_footer).updateBottomMarginForNavigationBar(0, bottom)
                insets
            }
            nativeToolbar.setAdaptiveMarginProvider(dev.oneuiproject.oneui.widget.AdaptiveCoordinatorLayout.MARGIN_PROVIDER_ZERO)
            nativeToolbar.setEdgeInsetHorizontal(0f)
            nativeToolbar.findViewById<dev.oneuiproject.oneui.widget.RoundedFrameLayout>(dev.oneuiproject.oneui.design.R.id.tbl_main_content).apply {
                roundedCorners = 0
                fillHorizontalPadding = false
            }
            nativeToolbar.findViewById<View>(dev.oneuiproject.oneui.design.R.id.tbl_bottom_corners).visibility = View.GONE
            nativeToolbar.setTitle(if (oneiosManager) "" else getString(R.string.oneios_title))
            if (oneiosManager) nativeToolbar.showNavigationButtonAsBack = false
        } else findViewById<View>(R.id.environment_window).setOnApplyWindowInsetsListener { root, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            root.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        toolbar().apply {
            if (oneiosManager) {
                navigationIcon = null
                setNavigationOnClickListener(null)
            } else {
                setNavigationIcon(Icons.drawable.ic_oui_back)
                setNavigationContentDescription(androidx.appcompat.R.string.abc_action_bar_up_description)
                setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
            }
        }
        val scroll = findViewById<NestedScrollView>(R.id.environment_scroll)
        scroll.apply {
            isNestedScrollingEnabled = !resources.getBoolean(R.bool.home_two_pane)
            seslSetFadingEdgeEnabled(true)
            seslSetFadingEdgeColor(getColor(R.color.preboot_page))
            seslSetFadingEdgeWindowBottomAlignment(nativeToolbar != null)
            seslSetAllowTopFadingEdgeWithoutEdgeToEdge(true)
        }
        findViewById<View>(R.id.environment_footer).addOnLayoutChangeListener { footer, _, _, _, _, _, _, _, _ ->
            // As on a system's page: the last row scrolls clear of the fixed button.
            val navigation = if (nativeToolbar != null) (footer.layoutParams as? ViewGroup.MarginLayoutParams)?.bottomMargin ?: 0 else 0
            val clearance = footer.height + navigation + dp(16)
            val fadeHeight = footer.height + navigation + dp(24)
            scroll.seslForceBottomFadingEdgeClamped(fadeHeight)
            scroll.invalidate()
            if (scroll.paddingBottom != clearance) {
                scroll.setPadding(scroll.paddingLeft, scroll.paddingTop, scroll.paddingRight, clearance)
                scroll.seslSetFadingEdgeEnabled(true, dp(24), fadeHeight)
            }
        }
        findViewById<OsArtworkView>(R.id.environment_artwork).bindArtwork(R.drawable.os_oneios)
        findViewById<TextView>(R.id.environment_title).text = getString(R.string.oneios_title)
        if (oneiosManager) {
            findViewById<View>(R.id.oneios_more).setOnClickListener { showMore(it) }
            blurGlassDecoration("oneios_menu_blur", 4f)
            blurGlassDecoration("oneios_action_blur", 6f)
        }
    }

    private fun blurGlassDecoration(tag: String, radiusDp: Float) {
        val radius = radiusDp * resources.displayMetrics.density
        findViewById<View>(R.id.environment_window).findViewWithTag<View>(tag)
            ?.setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.DECAL))
    }

    private fun showMore(anchor: View) {
        val popup = PopupMenu(this, anchor)
        popup.menu.add(0, 1, 0, "Appearance")
        popup.menu.add(0, 2, 1, getString(R.string.oneios_logs))
        popup.menu.add(0, 3, 2, getString(R.string.oneios_remove)).apply {
            isEnabled = !OneiosJob.state.busy && OneiosJob.state.status?.sessionOpen != true
        }
        popup.menu.add(0, 4, 3, "Import tester approval")
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> { showAppearance(); true }
                2 -> { startActivity(OneiosLogsActivity.intent(this)); true }
                3 -> { OneiosActions.confirmRemove(this); true }
                4 -> { chooseApproval(); true }
                else -> false
            }
        }
        popup.show()
    }

    private fun showAppearance() {
        val modes = arrayOf(OneiosAppearance.LIGHT, OneiosAppearance.DARK, OneiosAppearance.AUTO)
        val labels = arrayOf("Light", "Dark", "Automatic")
        AlertDialog.Builder(this)
            .setTitle("Appearance")
            .setSingleChoiceItems(labels, modes.indexOf(OneiosAppearance.selected(this))) { dialog, choice ->
                dialog.dismiss()
                OneiosAppearance.choose(this, modes[choice])
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        picker.save(outState)
    }

    override fun onStart() {
        super.onStart()
        // This page shows no byte count (Set up iOS 27 does): rows are built again only when something else changes.
        unsubscribe = OneiosJob.observeBy({ it.copy(done = 0, total = 0, bytesPerSecond = 0, etaSeconds = null, file = null, message = if (it.copying) null else it.message) }) { render(it) }
    }

    override fun onResume() {
        super.onResume()
        if (!OneiosJob.state.busy) OneiosJob.refresh(this)
    }

    override fun onStop() {
        unsubscribe?.invoke()
        unsubscribe = null
        super.onStop()
    }

    private fun render(s: OneiosJob.State) {
        if (isDestroyed) return
        val flow = s.flow
        val st = s.status
        val idle = !s.busy
        findViewById<TextView>(R.id.oneios_hero_status)?.text = getString(when {
            s.busy -> R.string.oneios_hero_working
            st?.sessionOpen == true -> R.string.oneios_hero_session
            flow.ready -> R.string.oneios_hero_ready
            st?.runtime == null -> R.string.oneios_hero_runtime
            st.image == null -> R.string.oneios_hero_image
            else -> R.string.oneios_hero_check
        })
        val column = findViewById<LinearLayout>(R.id.environment_cards)
        column.removeAllViews()

        // What runs now (a system page's busy card): a download or an import has its progress on Set up iOS 27.
        s.job?.let { job ->
            val busy = PrebootCards.section(column)
            CardRows.text(busy, s.message ?: OneiosActions.runningTitle(this, job), R.style.OneOS_Text_Caption, inList = true).apply {
                setPaddingRelative(paddingStart, dp(12), paddingEnd, dp(12))
            }
            if (s.copying) PrebootCards.row(busy, getString(R.string.systems_show_progress), chevron = true) {
                startActivity(OneiosSetupActivity.intent(this))
            }
        }

        // The iOS files on this phone, in the same grouped-row structure as Settings.
        val checks = PrebootCards.section(column, getString(R.string.oneios_state_title))
        PrebootCards.statusRow(checks, getString(R.string.oneios_runtime), tileValue(st?.runtime?.version, flow.runtime, st?.runtime?.placeholder == true), Icons.drawable.ic_oui_download, 0xFF007AFF.toInt())
        PrebootCards.statusRow(checks, getString(R.string.oneios_image), tileValue(st?.image?.let { "iOS ${it.version}" }, flow.image, false), Icons.drawable.ic_oui_file_type_zip, 0xFFF19A30.toInt())
        PrebootCards.statusRow(checks, getString(R.string.oneios_data),
            getString(if (st == null) R.string.environment_unknown else if (OneiosFlow.dataNew(st)) R.string.oneios_data_new else R.string.oneios_data_kept),
            Icons.drawable.ic_oui_folder_outline, 0xFF8E73D8.toInt())
        PrebootCards.statusRow(checks, getString(R.string.oneios_last_check),
            getString(when (flow.mark(OneiosFlow.Step.READY)) {
                OneiosFlow.Mark.DONE -> R.string.oneios_last_check_passed
                OneiosFlow.Mark.FAILED -> R.string.oneios_last_check_refused
                OneiosFlow.Mark.RUNNING -> R.string.oneios_checking
                else -> R.string.oneios_last_check_not_yet
            }), Icons.drawable.ic_oui_security_outline, 0xFF6D88A7.toInt())

        // What to do now, or what stops the switch, in plain words (a system page's "what stops the switch").
        val problem = flow.problem
        when {
            s.eligible == false -> PrebootCards.row(PrebootCards.section(column), getString(R.string.oneios_not_this_phone_title), getString(R.string.oneios_not_this_phone))
            s.offered == false -> {
                val section = PrebootCards.section(column)
                PrebootCards.row(
                    section, "Apply for tester access",
                    if (st?.requestCode != null) "Share this phone's request code with the project owner, then import the signed approval file they send back."
                    else "A readable device serial and root access are needed to create a request code.",
                    chevron = st?.requestCode != null,
                ) { st?.requestCode?.let(::shareRequestCode) }
                if (st?.requestCode != null) PrebootCards.row(
                    section, "Import tester approval", "Choose the signed approval file from the project owner.", chevron = true,
                ) { chooseApproval() }
            }
            problem != null && s.job == null -> {
                val fix = OneiosFlow.Next.of(problem.fix)
                PrebootCards.row(PrebootCards.section(column), problem.title, problem.line, chevron = problem.fix != OneiosFix.NONE, enabled = idle) {
                    if (problem.isNextStep) startActivity(OneiosSetupActivity.intent(this)) else OneiosActions.run(this, fix, picker)
                }
            }
            flow.ready && s.job == null -> PrebootCards.row(PrebootCards.section(column), getString(R.string.oneios_ready), getString(R.string.oneios_ready_line))
        }

        // The runtime: what is staged and its check, then the local file picker.
        val runtime = PrebootCards.section(column, getString(R.string.oneios_runtime))
        PrebootCards.row(
            runtime,
            flow.runtimeLine ?: getString(R.string.oneios_runtime_none_title),
            st?.runtime?.let { getString(R.string.oneios_runtime_details, it.xnuhost, it.sessionAbi, OneiosSystem.SESSION_ABI.toString(), it.imageFormats) }
                ?: getString(R.string.oneios_runtime_none),
        )
        PrebootCards.row(runtime, getString(R.string.oneios_have_file), getString(R.string.oneios_runtime_file_line), chevron = true, enabled = idle) {
            picker.pick(OneiosKind.RUNTIME)
        }

        // The image set: what is staged and its check; it only ever comes from a file.
        val image = PrebootCards.section(column, getString(R.string.oneios_image))
        PrebootCards.row(
            image,
            flow.imageLine ?: getString(R.string.oneios_image_none_title),
            st?.image?.let { getString(R.string.oneios_image_details, it.format, st?.runtime?.imageFormats ?: "?") }
                ?: getString(R.string.oneios_image_none),
        )
        PrebootCards.row(image, getString(R.string.oneios_have_file), getString(R.string.oneios_image_file_line), chevron = true, enabled = idle) {
            picker.pick(OneiosKind.IMAGE)
        }
        PrebootCards.row(image, getString(R.string.oneios_image_how), getString(R.string.oneios_image_how_line), chevron = true) {
            SystemsNav.open(this, "https://github.com/${OneiosReleases.REPO}#readme")
        }
        PrebootCards.row(image, getString(R.string.oneios_data), (flow.dataLine ?: getString(R.string.environment_unknown)) + "\n" + getString(R.string.oneios_data_line))

        // The return: an open session's way back, and how the last one came back.
        val session = PrebootCards.section(column, getString(R.string.last_title))
        if (st?.sessionOpen == true) {
            PrebootCards.row(session, getString(R.string.oneios_back), getString(R.string.oneios_back_line), chevron = true, enabled = idle) {
                OneiosJob.backToOneUi(this)
            }
        }
        val last = OneiosFlow.lastReturn(st)
        PrebootCards.row(
            session,
            last?.title ?: getString(R.string.last_none),
            last?.line ?: getString(R.string.oneios_last_none_line),
        )
        PrebootCards.row(session, getString(R.string.oneios_logs), getString(R.string.oneios_logs_line), chevron = true) {
            startActivity(OneiosLogsActivity.intent(this))
        }

        // Tools: OneiOS's phone checks beside One UI, and oneios-tool's flows (docs/oneios.md, "oneios-tool in the app").
        val tools = PrebootCards.section(column, getString(R.string.oneios_tools))
        PrebootCards.row(tools, getString(R.string.oneios_checks), getString(R.string.oneios_checks_line), chevron = true) {
            startActivity(OneiosChecksActivity.intent(this))
        }
        if (st?.runtime != null) {
            PrebootCards.row(tools, getString(R.string.oneios_make_image), getString(R.string.oneios_make_image_line), chevron = true,
                enabled = idle || OneiosToolJob.state.busy) { OneiosToolActivity.start(this, OneiosToolJob.Flow.MAKE_IMAGE) }
            PrebootCards.row(tools, getString(R.string.oneios_tool_sums), getString(R.string.oneios_tool_sums_line), chevron = true,
                enabled = idle || OneiosToolJob.state.busy) { OneiosToolActivity.start(this, OneiosToolJob.Flow.SUMS) }
        }

        if (st?.staged == true) {
            PrebootCards.row(PrebootCards.section(column, getString(R.string.oneios_manage)), getString(R.string.oneios_remove), getString(R.string.oneios_remove_line), chevron = true, enabled = idle) {
                OneiosActions.confirmRemove(this)
            }
        }
        bindAction(s, flow)
    }

    /** The fixed button: the one thing to do now, with a spinner while a job runs (as a system page's Boot). */
    private fun bindAction(s: OneiosJob.State, flow: OneiosFlow.View) {
        val waiting = s.busy || (s.status == null && s.failure == null && s.offered != false)
        findViewById<View>(R.id.environment_action_spinner).visibility = if (waiting) View.VISIBLE else View.GONE
        val next = flow.next
        // Not set up yet: Set up iOS 27, as a system's card says Set up; the steps are on that screen.
        val setUp = !waiting && (next == OneiosFlow.Next.GET_RUNTIME || next == OneiosFlow.Next.IMPORT_IMAGE) && flow.problem?.isNextStep != false
        val apply = next == OneiosFlow.Next.NOT_THIS_PHONE && s.eligible == true && s.status?.requestCode != null
        findViewById<Button>(R.id.environment_boot).apply {
            text = when {
                apply -> "Apply for access"
                next == OneiosFlow.Next.NOT_THIS_PHONE -> getString(R.string.catalog_not_available)
                setUp -> getString(R.string.oneios_set_up)
                else -> OneiosActions.label(this@OneiosActivity, next) ?: getString(R.string.oneios_switch)
            }
            isEnabled = !waiting && (next != OneiosFlow.Next.NOT_THIS_PHONE || apply)
            setTextColor(if (waiting) ColorStateList.valueOf(Color.TRANSPARENT) else actionTextColors)
            contentDescription = if (waiting) getString(R.string.oneios_checking) else text
            setOnClickListener {
                val now = OneiosJob.state
                if (now.busy) return@setOnClickListener
                val n = now.flow.next
                if (apply) now.status?.requestCode?.let(::shareRequestCode)
                else if (setUp) startActivity(OneiosSetupActivity.intent(this@OneiosActivity))
                else OneiosActions.run(this@OneiosActivity, n, picker)
            }
        }
    }

    private fun shareRequestCode(code: String) {
        val message = "OneiOS tester request\nModel: ${android.os.Build.MODEL}\nRequest code: $code"
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }, "Share OneiOS request"))
    }

    private fun tileValue(version: String?, check: OneiosFlow.Check, placeholder: Boolean): String = when {
        version == null -> getString(R.string.oneios_tile_none)
        placeholder -> getString(R.string.oneios_tile_value, version, getString(R.string.oneios_tile_placeholder))
        else -> getString(
            R.string.oneios_tile_value, version,
            getString(
                when (check) {
                    OneiosFlow.Check.PASSED -> R.string.oneios_tile_checked
                    OneiosFlow.Check.FAILED -> R.string.oneios_tile_check_failed
                    else -> R.string.oneios_tile_not_checked
                },
            ),
        )
    }

    private fun level(check: OneiosFlow.Check): Level = when (check) {
        OneiosFlow.Check.PASSED -> Level.OK
        OneiosFlow.Check.FAILED -> Level.BLOCK
        OneiosFlow.Check.NOT_STAGED -> Level.WARN
        OneiosFlow.Check.NOT_CHECKED -> Level.INFO
    }

    private fun toolbar(): Toolbar =
        findViewById<dev.oneuiproject.oneui.layout.ToolbarLayout>(R.id.environment_toolbar_layout)?.toolbar
            ?: findViewById(R.id.environment_toolbar)

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        fun intent(ctx: android.content.Context): Intent = Intent(ctx, OneiosActivity::class.java)
    }
}
