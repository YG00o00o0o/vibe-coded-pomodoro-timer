package com.example.pomodoro  // ← Change to your actual package name

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.os.CountDownTimer
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

// ─────────────────────────────────────────────
//  Data Model
// ─────────────────────────────────────────────

data class Task(val id: Int, val name: String, var isDone: Boolean = false)

// ─────────────────────────────────────────────
//  RecyclerView Adapter
// ─────────────────────────────────────────────

class TaskAdapter(private val tasks: MutableList<Task>) :
    RecyclerView.Adapter<TaskAdapter.ViewHolder>() {

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val cbTask: CheckBox = view.findViewById(R.id.cbTask)
        val tvTaskName: TextView = view.findViewById(R.id.tvTaskName)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_task, parent, false)
        return ViewHolder(view)
    }

    override fun getItemCount(): Int = tasks.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val task = tasks[position]

        holder.tvTaskName.text = task.name
        holder.cbTask.isChecked = task.isDone

        // Visual feedback: fade + strikethrough when done
        if (task.isDone) {
            holder.tvTaskName.alpha = 0.4f
            holder.tvTaskName.paintFlags =
                holder.tvTaskName.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
        } else {
            holder.tvTaskName.alpha = 1.0f
            holder.tvTaskName.paintFlags =
                holder.tvTaskName.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
        }

        // Detach listener before setting checked state to avoid recursive calls
        holder.cbTask.setOnCheckedChangeListener(null)
        holder.cbTask.setOnCheckedChangeListener { _, checked ->
            task.isDone = checked
            notifyItemChanged(position)
        }
    }
}

// ─────────────────────────────────────────────
//  MainActivity
// ─────────────────────────────────────────────

class MainActivity : AppCompatActivity() {

    // Timer mode constants
    private val POMODORO    = 0
    private val SHORT_BREAK = 1
    private val LONG_BREAK  = 2

    // Durations in milliseconds
    private val DURATIONS = longArrayOf(
        25 * 60 * 1000L,   // Pomodoro    – 25 min
         5 * 60 * 1000L,   // Short break –  5 min
        15 * 60 * 1000L    // Long break  – 15 min
    )

    private val MODE_LABELS = arrayOf(
        "Focus Time 🍅",
        "Short Break ☕",
        "Long Break 🌿"
    )

    // Timer state
    private var countDownTimer: CountDownTimer? = null
    private var timeLeftMs = DURATIONS[0]
    private var isRunning  = false
    private var currentMode = POMODORO

    // Task list
    private var taskIdCounter = 0
    private val taskList = mutableListOf<Task>()
    private lateinit var taskAdapter: TaskAdapter

    // ── Theme definitions: background color, button accent color ──
    data class Theme(val bgColor: Int, val accentColor: Int)

    private val themes = mapOf(
        "Rose"         to Theme(Color.parseColor("#E57373"), Color.parseColor("#C62828")),
        "Sea Foam"     to Theme(Color.parseColor("#4DB6AC"), Color.parseColor("#00695C")),
        "Slate"        to Theme(Color.parseColor("#78909C"), Color.parseColor("#263238")),
        "Classic Blue" to Theme(Color.parseColor("#1E88E5"), Color.parseColor("#0D47A1"))
    )
    private var activeTheme = themes["Rose"]!!

    // ── View references ──
    private lateinit var scrollView: ScrollView
    private lateinit var tvTimer: TextView
    private lateinit var tvMode: TextView
    private lateinit var btnStart: Button
    private lateinit var btnReset: Button
    private lateinit var btnPomodoro: Button
    private lateinit var btnShortBreak: Button
    private lateinit var btnLongBreak: Button
    private lateinit var etTask: EditText
    private lateinit var btnAddTask: Button
    private lateinit var rvTasks: RecyclerView
    private lateinit var tvEmptyTasks: TextView
    private lateinit var btnClearFinished: Button
    private lateinit var btnClearAll: Button

    // ─────────────────────────────────────────
    //  Lifecycle
    // ─────────────────────────────────────────

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        bindViews()
        setupRecyclerView()
        setupListeners()
        updateTimerDisplay()
        applyTheme("Rose")
    }

    override fun onDestroy() {
        super.onDestroy()
        countDownTimer?.cancel()
    }

    // ─────────────────────────────────────────
    //  Setup helpers
    // ─────────────────────────────────────────

    private fun bindViews() {
        scrollView      = findViewById(R.id.rootScrollView)
        tvTimer         = findViewById(R.id.tvTimer)
        tvMode          = findViewById(R.id.tvMode)
        btnStart        = findViewById(R.id.btnStart)
        btnReset        = findViewById(R.id.btnReset)
        btnPomodoro     = findViewById(R.id.btnPomodoro)
        btnShortBreak   = findViewById(R.id.btnShortBreak)
        btnLongBreak    = findViewById(R.id.btnLongBreak)
        etTask          = findViewById(R.id.etTask)
        btnAddTask      = findViewById(R.id.btnAddTask)
        rvTasks         = findViewById(R.id.rvTasks)
        tvEmptyTasks    = findViewById(R.id.tvEmptyTasks)
        btnClearFinished = findViewById(R.id.btnClearFinished)
        btnClearAll     = findViewById(R.id.btnClearAll)
    }

    private fun setupRecyclerView() {
        taskAdapter = TaskAdapter(taskList)
        rvTasks.layoutManager = LinearLayoutManager(this)
        rvTasks.adapter = taskAdapter
        rvTasks.addItemDecoration(
            DividerItemDecoration(this, DividerItemDecoration.VERTICAL)
        )
    }

    private fun setupListeners() {
        // ── Timer mode ──
        btnPomodoro.setOnClickListener   { switchMode(POMODORO)    }
        btnShortBreak.setOnClickListener { switchMode(SHORT_BREAK) }
        btnLongBreak.setOnClickListener  { switchMode(LONG_BREAK)  }

        // ── Timer control ──
        btnStart.setOnClickListener { toggleTimer() }
        btnReset.setOnClickListener { resetTimer()  }

        // ── Add task ──
        btnAddTask.setOnClickListener { addTask() }

        // Allow "Done" key on keyboard to add task
        etTask.setOnEditorActionListener { _, _, _ ->
            addTask()
            true
        }

        // ── Clear tasks ──
        btnClearFinished.setOnClickListener {
            taskList.removeAll { it.isDone }
            taskAdapter.notifyDataSetChanged()
            updateEmptyState()
        }

        btnClearAll.setOnClickListener {
            taskList.clear()
            taskAdapter.notifyDataSetChanged()
            updateEmptyState()
        }

        // ── Theme picker ──
        findViewById<Button>(R.id.btnThemeRose).setOnClickListener    { applyTheme("Rose")         }
        findViewById<Button>(R.id.btnThemeSeaFoam).setOnClickListener { applyTheme("Sea Foam")     }
        findViewById<Button>(R.id.btnThemeSlate).setOnClickListener   { applyTheme("Slate")        }
        findViewById<Button>(R.id.btnThemeBlue).setOnClickListener    { applyTheme("Classic Blue") }
    }

    // ─────────────────────────────────────────
    //  Task helpers
    // ─────────────────────────────────────────

    private fun addTask() {
        val name = etTask.text.toString().trim()
        if (name.isEmpty()) return
        taskList.add(Task(taskIdCounter++, name))
        taskAdapter.notifyItemInserted(taskList.size - 1)
        etTask.text.clear()
        updateEmptyState()
    }

    private fun updateEmptyState() {
        tvEmptyTasks.visibility = if (taskList.isEmpty()) View.VISIBLE else View.GONE
    }

    // ─────────────────────────────────────────
    //  Timer logic
    // ─────────────────────────────────────────

    private fun switchMode(mode: Int) {
        countDownTimer?.cancel()
        isRunning   = false
        currentMode = mode
        timeLeftMs  = DURATIONS[mode]
        updateTimerDisplay()
        btnStart.text = "▶  START"
    }

    private fun toggleTimer() {
        if (isRunning) {
            pauseTimer()
        } else {
            startTimer()
        }
    }

    private fun startTimer() {
        isRunning = true
        btnStart.text = "⏸  PAUSE"

        countDownTimer = object : CountDownTimer(timeLeftMs, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                timeLeftMs = millisUntilFinished
                updateTimerDisplay()
            }

            override fun onFinish() {
                isRunning  = false
                timeLeftMs = 0L
                updateTimerDisplay()
                btnStart.text = "▶  START"

                val msg = when (currentMode) {
                    POMODORO    -> "Pomodoro complete! Take a break 🎉"
                    SHORT_BREAK -> "Short break over — focus time! 💪"
                    else        -> "Long break over — back to work! 🚀"
                }
                Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    private fun pauseTimer() {
        countDownTimer?.cancel()
        isRunning = false
        btnStart.text = "▶  START"
    }

    private fun resetTimer() {
        countDownTimer?.cancel()
        isRunning  = false
        timeLeftMs = DURATIONS[currentMode]
        updateTimerDisplay()
        btnStart.text = "▶  START"
    }

    private fun updateTimerDisplay() {
        val totalSeconds = timeLeftMs / 1000
        val minutes = totalSeconds / 60
        val seconds  = totalSeconds % 60
        tvTimer.text = String.format("%02d:%02d", minutes, seconds)
        tvMode.text  = MODE_LABELS[currentMode]
    }

    // ─────────────────────────────────────────
    //  Theme application
    // ─────────────────────────────────────────

    private fun applyTheme(name: String) {
        val theme = themes[name] ?: return
        activeTheme = theme

        // Background
        scrollView.setBackgroundColor(theme.bgColor)

        // Start button: white background with themed text
        btnStart.backgroundTintList = ColorStateList.valueOf(Color.WHITE)
        btnStart.setTextColor(theme.bgColor)

        // Add task button: white background with themed text
        btnAddTask.backgroundTintList = ColorStateList.valueOf(Color.WHITE)
        btnAddTask.setTextColor(theme.bgColor)
    }
}
