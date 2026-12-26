package com.zulhanpedia.catatan.quu.ui.editor

import android.app.DatePickerDialog
import android.graphics.Paint
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.zulhanpedia.catatan.quu.data.model.ChecklistItem
import com.zulhanpedia.catatan.quu.databinding.ItemChecklistEditBinding
import com.zulhanpedia.catatan.quu.util.DateHelper

class ChecklistAdapter(
    private val items: MutableList<ChecklistItem>,
    private val defaultDateProvider: () -> Triple<Int, Int, Int> = { DateHelper.todayTriple() }
) : RecyclerView.Adapter<ChecklistAdapter.VH>() {

    inner class VH(val binding: ItemChecklistEditBinding) : RecyclerView.ViewHolder(binding.root) {
        var watcher: TextWatcher? = null
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemChecklistEditBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        val binding = holder.binding

        holder.watcher?.let { binding.etItemText.removeTextChangedListener(it) }
        binding.cbDone.setOnCheckedChangeListener(null)

        binding.cbDone.isChecked = item.checked
        if (binding.etItemText.text.toString() != item.text) {
            binding.etItemText.setText(item.text)
        }
        binding.btnItemDate.text = item.formattedDate() ?: "Atur tanggal"
        applyStrike(binding.etItemText, binding.btnItemDate, item.checked)

        binding.btnItemDate.setOnClickListener {
            val pos = holder.bindingAdapterPosition
            if (pos == RecyclerView.NO_POSITION || pos !in items.indices) return@setOnClickListener
            val current = items[pos]
            val fallback = defaultDateProvider()
            val curDay = current.day ?: fallback.first
            val curMonthZero = (current.month ?: fallback.second) - 1
            val curYear = current.year ?: fallback.third

            DatePickerDialog(binding.root.context, { _, y, mZero, d ->
                val activePos = holder.bindingAdapterPosition
                if (activePos != RecyclerView.NO_POSITION && activePos in items.indices) {
                    val updated = items[activePos].copy(day = d, month = mZero + 1, year = y)
                    items[activePos] = updated
                    binding.btnItemDate.text = updated.formattedDate() ?: "Atur tanggal"
                }
            }, curYear, curMonthZero, curDay).show()
        }

        binding.cbDone.setOnCheckedChangeListener { _, isChecked ->
            val pos = holder.bindingAdapterPosition
            if (pos != RecyclerView.NO_POSITION && pos in items.indices) {
                items[pos] = items[pos].copy(checked = isChecked)
                applyStrike(binding.etItemText, binding.btnItemDate, isChecked)
            }
        }

        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val pos = holder.bindingAdapterPosition
                if (pos != RecyclerView.NO_POSITION && pos in items.indices) {
                    items[pos] = items[pos].copy(text = s?.toString() ?: "")
                }
            }
        }
        binding.etItemText.addTextChangedListener(watcher)
        holder.watcher = watcher

        binding.btnRemoveItem.setOnClickListener {
            val pos = holder.bindingAdapterPosition
            if (pos != RecyclerView.NO_POSITION && pos in items.indices) {
                // Lepas listener & fokus terlebih dulu agar baris kosong/aktif tidak tertahan
                holder.watcher?.let { w -> binding.etItemText.removeTextChangedListener(w) }
                holder.watcher = null
                binding.cbDone.setOnCheckedChangeListener(null)
                binding.etItemText.clearFocus()
                items.removeAt(pos)
                notifyDataSetChanged()
            }
        }
    }

    override fun getItemCount(): Int = items.size

    fun addEmptyItem(): Int {
        val (d, m, y) = defaultDateProvider()
        items.add(ChecklistItem(text = "", checked = false, day = d, month = m, year = y))
        val newIndex = items.size - 1
        notifyDataSetChanged()
        return newIndex
    }

    fun getCleanItems(): List<ChecklistItem> {
        val (d, m, y) = defaultDateProvider()
        return items
            .filter { it.text.isNotBlank() }
            .map { item ->
                if (item.day != null && item.month != null && item.year != null) item
                else item.copy(day = d, month = m, year = y)
            }
    }

    private fun applyStrike(
        textView: android.widget.EditText,
        dateView: android.widget.TextView,
        checked: Boolean
    ) {
        textView.paintFlags = if (checked) {
            textView.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
        } else {
            textView.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
        }
        textView.alpha = if (checked) 0.55f else 1.0f
        dateView.alpha = if (checked) 0.55f else 1.0f
    }
}
