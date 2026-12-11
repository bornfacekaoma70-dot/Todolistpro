package com.example.todolistpro

import android.content.res.ColorStateList
import android.graphics.Paint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.todolistpro.databinding.ItemTaskBinding

class TaskAdapter(
    private val onToggle: (Task) -> Unit,
    private val onEdit: (Task) -> Unit,
    private val onDelete: (Task) -> Unit
) : RecyclerView.Adapter<TaskAdapter.ViewHolder>() {

    private var items: List<Task> = emptyList()
    var categories: List<Cat> = emptyList()

    fun submit(list: List<Task>) {
        items = list
        notifyDataSetChanged()
    }

    class ViewHolder(val b: ItemTaskBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemTaskBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val task = items[position]
        val b = holder.b
        val ctx = b.root.context

        // Title, with a strikethrough when the task is done
        b.tvTitle.text = task.title
        b.tvTitle.paintFlags = if (task.done) {
            b.tvTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
        } else {
            b.tvTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
        }
        b.root.alpha = if (task.done) 0.55f else 1f

        // Category badge colour comes from the category list
        b.tvCategory.text = task.category
        val color = categories.firstOrNull { it.name == task.category }?.color
            ?: ContextCompat.getColor(ctx, R.color.muted)
        b.tvCategory.backgroundTintList = ColorStateList.valueOf(color)

        // Due date text; red if overdue and not done
        val due = task.dueDate
        if (due == null) {
            b.tvDue.text = ctx.getString(R.string.no_due_date)
            b.tvDue.setTextColor(ContextCompat.getColor(ctx, R.color.muted))
        } else {
            val overdue = !task.done && due < startOfToday()
            b.tvDue.text = if (overdue) "Overdue: ${formatDate(due)}" else "Due ${formatDate(due)}"
            b.tvDue.setTextColor(
                ContextCompat.getColor(ctx, if (overdue) R.color.overdue else R.color.muted)
            )
        }

        // Remove the old listener before setting the checkbox state (recycled rows)
        b.cbDone.setOnCheckedChangeListener(null)
        b.cbDone.isChecked = task.done
        b.cbDone.setOnCheckedChangeListener { _, _ -> onToggle(task) }

        b.root.setOnClickListener { onEdit(task) }
        b.btnDelete.setOnClickListener { onDelete(task) }
    }
}