package com.truthdare.spinthebottle.ui.adapters

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.RecyclerView
import com.truthdare.spinthebottle.R
import com.truthdare.spinthebottle.data.model.VictimPlayer

class PlayerVictimAdapter(
    private val players: MutableList<VictimPlayer>,
    private val onDeleteClick: (VictimPlayer) -> Unit,
    private val onEditDone: (VictimPlayer) -> Unit,
    private val onScrollRequest: (Int) -> Unit
) : RecyclerView.Adapter<PlayerVictimAdapter.PlayerViewHolder>() {

    inner class PlayerViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvPlayerName: TextView = itemView.findViewById(R.id.tvPlayerName)
        val etPlayerName: EditText = itemView.findViewById(R.id.etPlayerName)
        val ivCancel: ImageView = itemView.findViewById(R.id.ivCancel)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PlayerViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.victim_player_item, parent, false)
        return PlayerViewHolder(view)
    }

    override fun onBindViewHolder(holder: PlayerViewHolder, position: Int) {
        val player = players[position]
        holder.tvPlayerName.text = player.victimName
        holder.etPlayerName.setText(player.victimName)

        holder.tvPlayerName.setOnClickListener {
            holder.tvPlayerName.visibility = View.GONE
            holder.etPlayerName.visibility = View.VISIBLE
            holder.etPlayerName.requestFocus()
            holder.etPlayerName.setSelection(holder.etPlayerName.text.length)

            val imm = holder.itemView.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showSoftInput(holder.etPlayerName, InputMethodManager.SHOW_IMPLICIT)

            //  Direct scroll  - NO DELAY
            Handler(Looper.getMainLooper()).postDelayed({
                onScrollRequest(position)
            }, 150)
        }

        holder.etPlayerName.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                val newName = holder.etPlayerName.text.toString().trim()
                val context = holder.itemView.context

                if (newName.isEmpty()) {
                    Toast.makeText(context, "Player name cannot be empty", Toast.LENGTH_SHORT).show()
                    return@setOnEditorActionListener true
                }

                val isDuplicate = players.any {
                    it.victimName.equals(newName, ignoreCase = true) && it.id != player.id
                }
                if (isDuplicate) {
                    Toast.makeText(context, "Name already exists", Toast.LENGTH_SHORT).show()
                    return@setOnEditorActionListener true
                }

                holder.tvPlayerName.text = newName
                holder.etPlayerName.visibility = View.GONE
                holder.tvPlayerName.visibility = View.VISIBLE

                val imm = context.getSystemService(Activity.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.hideSoftInputFromWindow(holder.etPlayerName.windowToken, 0)

                player.victimName = newName
                onEditDone(player)

                true
            } else false
        }

        holder.ivCancel.setOnClickListener {
            onDeleteClick(player)
        }
    }

    override fun getItemCount() = players.size

    fun setPlayers(players: List<VictimPlayer>) {
        this.players.clear()
        this.players.addAll(players)
        notifyDataSetChanged()
    }
}