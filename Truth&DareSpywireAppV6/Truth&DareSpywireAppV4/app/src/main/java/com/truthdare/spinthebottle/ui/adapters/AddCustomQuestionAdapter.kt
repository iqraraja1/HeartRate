package com.truthdare.spinthebottle.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.truthdare.spinthebottle.R
import com.truthdare.spinthebottle.data.model.Question

class AddCustomQuestionAdapter(
    private val onDelete: (Question) -> Unit
) : ListAdapter<Question, AddCustomQuestionAdapter.QuestionViewHolder>(DiffCallback()) {

    inner class QuestionViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvType: TextView = itemView.findViewById(R.id.tvTypee)
        private val tvQuestion: TextView = itemView.findViewById(R.id.tvQuestion)
        private val btnDelete: ImageView = itemView.findViewById(R.id.ivdeleteQuestion)

        init {
            btnDelete.setOnClickListener {
                val position = adapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    onDelete(getItem(position))
                }
            }
        }

        fun bind(question: Question) {
            tvType.text = if (question.type.equals("truth", ignoreCase = true)) "Truth" else "Dare"
            tvQuestion.text = question.text
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): QuestionViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val view = inflater.inflate(R.layout.custom_questions_item, parent, false)
        return QuestionViewHolder(view)
    }

    override fun onBindViewHolder(holder: QuestionViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class DiffCallback : DiffUtil.ItemCallback<Question>() {
        override fun areItemsTheSame(oldItem: Question, newItem: Question): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: Question, newItem: Question): Boolean =
            oldItem.text == newItem.text && oldItem.type == newItem.type
    }
}
