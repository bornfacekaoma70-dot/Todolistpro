package com.example.todolistpro

import android.app.DatePickerDialog
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.todolistpro.databinding.ActivityMainBinding
import com.example.todolistpro.databinding.DialogCategoryBinding
import com.example.todolistpro.databinding.DialogTaskBinding
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import java.util.Calendar

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var tasks: MutableList<Task>
    private lateinit var categories: MutableList<Cat>
    private lateinit var adapter: TaskAdapter
    private var filter: String? = null   // null means "All"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Load saved data from SharedPreferences
        tasks = TaskStorage.load(this)
        categories = CategoryStore.load(this)

        adapter = TaskAdapter(
            onToggle = { task ->
                task.done = !task.done
                persistAndRefresh()
            },
            onEdit = { task -> showTaskDialog(task) },
            onDelete = { task -> deleteTask(task) }
        )
        binding.rvTasks.layoutManager = LinearLayoutManager(this)
        binding.rvTasks.adapter = adapter

        binding.fabAdd.setOnClickListener { showTaskDialog(null) }
        binding.btnManage.setOnClickListener { showManageDialog() }

        buildFilterChips()
        refresh()
    }

    // ---------- Filter chips (built from the category list) ----------

    private fun buildFilterChips() {
        val group = binding.chipGroupFilter
        group.setOnCheckedStateChangeListener(null)
        group.removeAllViews()

        // If the active filter category was removed, fall back to All
        if (filter != null && categories.none { it.name == filter }) filter = null

        addFilterChip("All", null)
        categories.forEach { addFilterChip(it.name, it.name) }

        group.setOnCheckedStateChangeListener { g, checkedIds ->
            val chip = checkedIds.firstOrNull()?.let { g.findViewById<Chip>(it) }
            filter = chip?.tag as String?
            refresh()
        }
    }

    private fun addFilterChip(label: String, value: String?) {
        val chip = layoutInflater.inflate(
            R.layout.chip_choice, binding.chipGroupFilter, false
        ) as Chip
        chip.id = View.generateViewId()
        chip.text = label
        chip.tag = value
        binding.chipGroupFilter.addView(chip)
        chip.isChecked = (value == filter)
    }

    // ---------- Manage categories ----------

    private fun showManageDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Manage categories")
            .setItems(arrayOf("Add category", "Remove category")) { _, which ->
                if (which == 0) showAddCategoryDialog() else showRemoveCategoryDialog()
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun showAddCategoryDialog() {
        val d = DialogCategoryBinding.inflate(layoutInflater)

        val dialog: AlertDialog = MaterialAlertDialogBuilder(this)
            .setTitle("New category")
            .setView(d.root)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Add", null)   // set below so we can validate first
            .create()

        dialog.show()
        d.etName.requestFocus()
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val name = d.etName.text.toString().trim()
            when {
                name.isEmpty() -> {
                    d.tilName.error = "Type a name first"
                    return@setOnClickListener
                }
                name.equals("All", ignoreCase = true) -> {
                    d.tilName.error = "\"All\" is reserved"
                    return@setOnClickListener
                }
                categories.any { it.name.equals(name, ignoreCase = true) } -> {
                    d.tilName.error = "That category already exists"
                    return@setOnClickListener
                }
            }
            categories.add(Cat(name, CategoryStore.nextColor(categories)))
            CategoryStore.save(this, categories)
            buildFilterChips()
            refresh()
            dialog.dismiss()
        }
    }

    private fun showRemoveCategoryDialog() {
        if (categories.size <= 1) {
            Snackbar.make(binding.root, "Keep at least one category", Snackbar.LENGTH_SHORT)
                .setAnchorView(binding.fabAdd)
                .show()
            return
        }
        val names = categories.map { it.name }.toTypedArray()
        MaterialAlertDialogBuilder(this)
            .setTitle("Remove which category?")
            .setItems(names) { _, index -> confirmRemoveCategory(categories[index]) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun confirmRemoveCategory(cat: Cat) {
        val affected = tasks.count { it.category == cat.name }
        val target = categories.first { it.name != cat.name }.name
        val message = if (affected == 0) {
            "No tasks use this category."
        } else {
            "$affected task(s) will be moved to \"$target\"."
        }

        MaterialAlertDialogBuilder(this)
            .setTitle("Remove \"${cat.name}\"?")
            .setMessage(message)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Remove") { _, _ ->
                tasks.filter { it.category == cat.name }.forEach { it.category = target }
                categories.remove(cat)
                CategoryStore.save(this, categories)
                buildFilterChips()
                persistAndRefresh()
            }
            .show()
    }

    // ---------- Add / edit task ----------

    private fun showTaskDialog(existing: Task?) {
        val d = DialogTaskBinding.inflate(layoutInflater)
        var pickedDate: Long? = existing?.dueDate

        fun updateDateViews() {
            val date = pickedDate
            d.btnPickDate.text =
                if (date == null) getString(R.string.set_due_date) else formatDate(date)
            d.btnClearDate.visibility = if (date == null) View.GONE else View.VISIBLE
        }

        // Build one chip per category; pre-select the task's category when editing
        val selectedName = existing?.category?.takeIf { n -> categories.any { it.name == n } }
            ?: categories.first().name
        categories.forEach { cat ->
            val chip = layoutInflater.inflate(
                R.layout.chip_choice, d.chipGroupCategory, false
            ) as Chip
            chip.id = View.generateViewId()
            chip.text = cat.name
            chip.tag = cat.name
            d.chipGroupCategory.addView(chip)
            chip.isChecked = (cat.name == selectedName)
        }

        // Pre-fill the title when editing
        if (existing != null) {
            d.etTitle.setText(existing.title)
            d.etTitle.setSelection(existing.title.length)
        }
        updateDateViews()

        d.btnPickDate.setOnClickListener {
            val cal = Calendar.getInstance()
            pickedDate?.let { cal.timeInMillis = it }
            DatePickerDialog(
                this,
                { _, year, month, day ->
                    val c = Calendar.getInstance()
                    c.set(year, month, day, 0, 0, 0)
                    c.set(Calendar.MILLISECOND, 0)
                    pickedDate = c.timeInMillis
                    updateDateViews()
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
            ).show()
        }
        d.btnClearDate.setOnClickListener {
            pickedDate = null
            updateDateViews()
        }

        val dialog: AlertDialog = MaterialAlertDialogBuilder(this)
            .setTitle(if (existing == null) "New task" else "Edit task")
            .setView(d.root)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save", null)   // set below so we can validate first
            .create()

        dialog.show()
        d.etTitle.requestFocus()
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val title = d.etTitle.text.toString().trim()
            if (title.isEmpty()) {
                d.tilTitle.error = "Type a task first"
                return@setOnClickListener
            }
            val checkedChip = d.chipGroupCategory
                .findViewById<Chip>(d.chipGroupCategory.checkedChipId)
            val category = (checkedChip?.tag as? String) ?: categories.first().name

            if (existing == null) {
                tasks.add(Task(System.currentTimeMillis(), title, category, pickedDate))
            } else {
                existing.title = title
                existing.category = category
                existing.dueDate = pickedDate
            }
            persistAndRefresh()
            dialog.dismiss()
        }
    }

    // ---------- Delete, save, refresh ----------

    private fun deleteTask(task: Task) {
        val index = tasks.indexOf(task)
        if (index < 0) return
        tasks.removeAt(index)
        persistAndRefresh()

        Snackbar.make(binding.root, "Task deleted", Snackbar.LENGTH_LONG)
            .setAnchorView(binding.fabAdd)
            .setAction("Undo") {
                tasks.add(index.coerceAtMost(tasks.size), task)
                persistAndRefresh()
            }
            .show()
    }

    private fun persistAndRefresh() {
        TaskStorage.save(this, tasks)
        refresh()
    }

    // Applies the category filter, sorts, and updates the screen
    private fun refresh() {
        val visible = tasks
            .filter { filter == null || it.category == filter }
            .sortedWith(
                compareBy<Task>(
                    { it.done },                        // unfinished first
                    { it.dueDate ?: Long.MAX_VALUE },   // then earliest due date
                    { it.id }                           // then oldest first
                )
            )
        adapter.categories = categories
        adapter.submit(visible)
        binding.tvEmpty.visibility = if (visible.isEmpty()) View.VISIBLE else View.GONE
        binding.tvSummary.text =
            getString(R.string.summary, tasks.count { it.done }, tasks.size)
    }
}