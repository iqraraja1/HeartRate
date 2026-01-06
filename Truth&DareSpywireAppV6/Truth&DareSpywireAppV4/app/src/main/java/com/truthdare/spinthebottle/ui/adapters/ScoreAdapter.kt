package com.truthdare.spinthebottle.ui.adapters

import android.content.res.ColorStateList
import android.graphics.Color
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.recyclerview.widget.RecyclerView
import com.truthdare.spinthebottle.R

class ScoreAdapter(private val players: List<Pair<String, Int>>) :
    RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val TYPE_TOP_PLAYER = 0
        private const val TYPE_NORMAL_PLAYER = 1
        private const val TAG = "ScoreAdapter"
    }

    init {
        Log.d(TAG, "Adapter initialized with ${players.size} players")
        players.forEachIndexed { index, player ->
            Log.d(TAG, "Init - Position $index: ${player.first} = ${player.second}")
        }
    }

    // Top 3 player layout
    inner class TopPlayerViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val imgMedal: ImageView = view.findViewById(R.id.imgMedal)
        val tvPlayerName: TextView = view.findViewById(R.id.tvPlayerName)
        val tvScore: TextView = view.findViewById(R.id.tvScore)
        val bg:ConstraintLayout = view.findViewById(R.id.top_bg)

        init {
            Log.d(TAG, "TopPlayerViewHolder created")
        }
    }

    // Normal player layout
    inner class PlayerViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvRank: TextView = view.findViewById(R.id.imgMedal_n)
        val tvPlayerNames: TextView = view.findViewById(R.id.tvPlayerName_n)
        val tvScores: TextView = view.findViewById(R.id.tvScore_n)

        init {
            Log.d(TAG, "PlayerViewHolder created")
        }
    }

    override fun getItemViewType(position: Int): Int {
        val type = if (position < 3) TYPE_TOP_PLAYER else TYPE_NORMAL_PLAYER
        Log.d(TAG, "getItemViewType($position) = $type")
        return type
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        Log.d(TAG, "onCreateViewHolder called - viewType: $viewType")
        Log.d(TAG, "Parent dimensions: ${parent.width}x${parent.height}")

        return if (viewType == TYPE_TOP_PLAYER) {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.players_top_score_items, parent, false)
            Log.d(TAG, "Created TOP player view")
            TopPlayerViewHolder(view)
        } else {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.player_normal_score_items, parent, false)
            Log.d(TAG, "Created NORMAL player view")
            PlayerViewHolder(view)
        }
    }

    override fun getItemCount(): Int {
        Log.d(TAG, "getItemCount() called - returning ${players.size}")
        return players.size
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        Log.d(TAG, "===== onBindViewHolder START =====")
        Log.d(TAG, "Position: $position, Holder type: ${holder.javaClass.simpleName}")

        if (position >= players.size) {
            Log.e(TAG, "ERROR: Position $position >= players.size ${players.size}")
            return
        }

        val (name, score) = players[position]
        Log.d(TAG, "Binding: $name with score $score")

        when (holder) {
            is TopPlayerViewHolder -> {
                Log.d(TAG, "Binding as TOP player")
                holder.tvPlayerName.text = name
                holder.tvScore.text = if (score < 10) "0$score" else score.toString()

                // Set medal, background tint, and text colors based on position
                when (position) {
                    0 -> {
                        holder.imgMedal.setImageResource(R.drawable.first_position)
                        holder.bg.backgroundTintList =
                            ColorStateList.valueOf(Color.parseColor("#FFC737"))
                        holder.tvPlayerName.setTextColor(Color.parseColor("#E07B00"))
                        holder.tvScore.setTextColor(Color.parseColor("#E07B00"))
                    }
                    1 -> {
                        holder.imgMedal.setImageResource(R.drawable.second_position)
                        holder.bg.backgroundTintList =
                            ColorStateList.valueOf(Color.parseColor("#FFB36D"))
                        holder.tvPlayerName.setTextColor(Color.parseColor("#702900")) // Dark silver
                        holder.tvScore.setTextColor(Color.parseColor("#702900"))
                    }
                    else -> {
                        holder.imgMedal.setImageResource(R.drawable.third_position)
                        holder.bg.backgroundTintList =
                            ColorStateList.valueOf(Color.parseColor("#C4CDD2"))
                        holder.tvPlayerName.setTextColor(Color.parseColor("#666862")) // Saddle brown
                        holder.tvScore.setTextColor(Color.parseColor("#666862"))
                    }
                }

                Log.d(TAG, "Top player bound: Name=${holder.tvPlayerName.text}, Score=${holder.tvScore.text}")
            }
            is PlayerViewHolder -> {
                Log.d(TAG, "Binding as NORMAL player")
                holder.tvRank.text = "#${position + 1}"
                holder.tvPlayerNames.text = name
                holder.tvScores.text = if (score < 10) "0$score" else score.toString()

                Log.d(TAG, "Normal player bound: Rank=${holder.tvRank.text}, Name=${holder.tvPlayerNames.text}, Score=${holder.tvScores.text}")
            }
            else -> {
                Log.e(TAG, "ERROR: Unknown holder type!")
            }
        }

        Log.d(TAG, "===== onBindViewHolder END =====")
    }

    override fun onViewAttachedToWindow(holder: RecyclerView.ViewHolder) {
        super.onViewAttachedToWindow(holder)
        Log.d(TAG, "View attached to window at position ${holder.adapterPosition}")
    }

    override fun onViewDetachedFromWindow(holder: RecyclerView.ViewHolder) {
        super.onViewDetachedFromWindow(holder)
        Log.d(TAG, "View detached from window at position ${holder.adapterPosition}")
    }
}