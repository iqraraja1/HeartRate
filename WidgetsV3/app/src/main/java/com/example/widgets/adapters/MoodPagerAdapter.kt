package com.example.widgets.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.widgets.R

class MoodPagerAdapter(
    private val moods: List<Int>
) : RecyclerView.Adapter<MoodPagerAdapter.MoodViewHolder>() {

    private val holders = mutableMapOf<Int, MoodViewHolder>()

    inner class MoodViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val faceView: ImageView = itemView.findViewById(R.id.customFaceView)
        val text: TextView = itemView.findViewById(R.id.tvTitleMood)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MoodViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.mood_types_layout, parent, false)
        return MoodViewHolder(view)
    }

    override fun onBindViewHolder(holder: MoodViewHolder, position: Int) {
        holders[position] = holder

        // Initial sad face for first position
        if (position == 0) {
            holder.faceView.setImageResource(R.drawable.sad_face)
        }

        // Set text
        when (moods[position]) {
            0 -> {
                holder.text.text = holder.itemView.context.getString(R.string.sad).uppercase()
                holder.text.setTextColor(
                    ContextCompat.getColor(
                        holder.itemView.context,
                        R.color.sad_active
                    )
                )
            }
            1 -> {
                holder.text.text = holder.itemView.context.getString(R.string.calm).uppercase()
                holder.text.setTextColor(
                    ContextCompat.getColor(
                        holder.itemView.context,
                        R.color.calm_active
                    )
                )
            }
            2 -> {
                holder.text.text = holder.itemView.context.getString(R.string.happy).uppercase()
                holder.text.setTextColor(
                    ContextCompat.getColor(
                        holder.itemView.context,
                        R.color.happy_active
                    )
                )
            }
            3 -> {
                holder.text.text = holder.itemView.context.getString(R.string.angry).uppercase()
                holder.text.setTextColor(
                    ContextCompat.getColor(
                        holder.itemView.context,
                        R.color.angry_active
                    )
                )
            }
            4 -> {
                holder.text.text = holder.itemView.context.getString(R.string.anxious).uppercase()
                holder.text.setTextColor(
                    ContextCompat.getColor(
                        holder.itemView.context,
                        R.color.anxious_active
                    )
                )
            }
        }

//        // NO ANIMATION - Text will animate with page transition automatically
//        holder.text.alpha = 1f
//        holder.text.translationX = 0f
    }

    override fun getItemCount() = moods.size

    fun getFaceViewAt(position: Int): ImageView? = holders[position]?.faceView


    override fun onViewAttachedToWindow(holder: MoodViewHolder) {
        super.onViewAttachedToWindow(holder)
        val pos = holder.adapterPosition
        if (pos != RecyclerView.NO_POSITION) holders[pos] = holder
    }

    override fun onViewDetachedFromWindow(holder: MoodViewHolder) {
        super.onViewDetachedFromWindow(holder)
        val pos = holder.adapterPosition
        holders.remove(pos)
    }

    // Correct working accessors
    fun getPageView(position: Int): View? = holders[position]?.itemView
    fun getTextViewAt(position: Int): TextView? = holders[position]?.text
}