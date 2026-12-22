package io.github.coolrame.dailypill

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private lateinit var prefs: PillPrefs

    private lateinit var imgStatus: ImageView
    private lateinit var txtStatus: TextView
    private lateinit var txtSub: TextView
    private lateinit var txtSync: TextView
    private lateinit var editToken: EditText
    private lateinit var editBaseUrl: EditText
    private lateinit var txtSaved: TextView
    private lateinit var btnTake: Button
    private lateinit var btnUndo: Button
    private lateinit var btnRefresh: Button
    private lateinit var btnSave: Button

    private val mainHandler = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private var busy = false
    private var destroyed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = PillPrefs(this)

        imgStatus = findViewById(R.id.imgStatus)
        txtStatus = findViewById(R.id.txtStatus)
        txtSub = findViewById(R.id.txtSub)
        txtSync = findViewById(R.id.txtSync)
        editToken = findViewById(R.id.editToken)
        editBaseUrl = findViewById(R.id.editBaseUrl)
        txtSaved = findViewById(R.id.txtSaved)
        btnTake = findViewById(R.id.btnTake)
        btnUndo = findViewById(R.id.btnUndo)
        btnRefresh = findViewById(R.id.btnRefresh)
        btnSave = findViewById(R.id.btnSave)

        editBaseUrl.setText(prefs.baseUrl)
        editToken.setText(prefs.token)

        btnTake.setOnClickListener { runAction("take") }
        btnUndo.setOnClickListener { runAction("undo") }
        btnRefresh.setOnClickListener { runAction("status") }
        btnSave.setOnClickListener { saveSettings() }

        render()
    }

    override fun onResume() {
        super.onResume()
        render()
        if (prefs.token.isNotBlank()) runAction("status", silent = true)
    }

    override fun onDestroy() {
        destroyed = true
        io.shutdown()
        super.onDestroy()
    }

    private fun saveSettings() {
        val token = editToken.text.toString().trim()
        val base = editBaseUrl.text.toString().trim().ifBlank { PillPrefs.DEFAULT_BASE_URL }
        prefs.token = token
        prefs.baseUrl = base
        editBaseUrl.setText(prefs.baseUrl)
        txtSaved.text =
            if (token.isBlank()) getString(R.string.saved_need_token) else getString(R.string.saved_ok)
        PillWidgetProvider.updateAll(applicationContext)
        if (token.isNotBlank()) runAction("status", silent = true)
    }

    private fun runAction(action: String, silent: Boolean = false) {
        if (busy) return
        val token = prefs.token
        if (token.isBlank()) {
            setSync(getString(R.string.need_token), true)
            render()
            PillWidgetProvider.updateAll(applicationContext)
            return
        }
        val prev = prefs.loadToday() ?: PillOps.notTaken()
        val ctx = applicationContext
        val baseUrl = prefs.baseUrl
        busy = true

        if (action == "take" || action == "undo") {
            val optimistic =
                if (action == "take") PillOps.optimisticTake(prev) else PillOps.optimisticUndo(prev)
            prefs.save(optimistic)
            render()
            setSync(getString(R.string.saving), false)
            PillWidgetProvider.updateAll(ctx)
        } else if (!silent) {
            setSync(getString(R.string.loading), false)
        }

        io.execute {
            try {
                val fresh = PillApi.call(baseUrl, token, action)
                prefs.save(fresh)
                PillWidgetProvider.updateAll(ctx)
                mainHandler.post {
                    busy = false
                    if (destroyed) return@post
                    render()
                    setSync(if (action == "status") "" else getString(R.string.saved_ok), false)
                }
            } catch (e: Exception) {
                if (action == "take" || action == "undo") {
                    prefs.save(prev)
                    PillWidgetProvider.updateAll(ctx)
                }
                mainHandler.post {
                    busy = false
                    if (destroyed) return@post
                    render()
                    val message =
                        if (action == "status") getString(R.string.offline) else getString(R.string.save_failed)
                    setSync(message, true)
                }
            }
        }
    }

    private fun render() {
        val state = prefs.loadToday()
        val taken = state != null && state.taken
        val hasToken = prefs.token.isNotBlank()

        if (taken && state != null) {
            imgStatus.setImageResource(R.drawable.pill_done)
            txtStatus.text = getString(R.string.status_taken, state.displayTime)
            txtSub.text = if (state.streak > 0) getString(R.string.streak_sub, state.streak) else ""
            btnTake.isEnabled = false
            btnUndo.isEnabled = true
            btnTake.alpha = 0.45f
            btnUndo.alpha = 1f
        } else {
            imgStatus.setImageResource(R.drawable.pill_capsule)
            txtStatus.text = getString(R.string.status_not_taken)
            txtSub.text = if (hasToken) getString(R.string.today_hint) else getString(R.string.hint_need_token)
            btnTake.isEnabled = hasToken
            btnUndo.isEnabled = false
            btnTake.alpha = if (hasToken) 1f else 0.45f
            btnUndo.alpha = 0.45f
        }
    }

    private fun setSync(message: String, isError: Boolean) {
        txtSync.text = message
        txtSync.setTextColor(getColor(if (isError) R.color.error else R.color.ink_soft))
    }
}
