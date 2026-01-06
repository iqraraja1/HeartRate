package com.truthdare.spinthebottle.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.truthdare.spinthebottle.R
import com.truthdare.spinthebottle.data.model.Player

class PlayersAdapter (
    private val players: MutableList<Player>,
    private val onDeleteClick: (Player) -> Unit
):RecyclerView.Adapter<PlayersAdapter.PlayerViewHolder>(){

        inner class PlayerViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val profileImage: ImageView = itemView.findViewById(R.id.profile_img)
        val tvName: TextView = itemView.findViewById(R.id.tvplayerName)
        val gender: TextView = itemView.findViewById(R.id.tvGender)
        val  imgIcon:ImageView = itemView.findViewById(R.id.ivMale)
        val btnDelete: ImageView = itemView.findViewById(R.id.ivCancel)
    }


    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ):PlayerViewHolder {
        val view =LayoutInflater.from(parent.context).inflate(R.layout.player_item,parent,false)
        return PlayerViewHolder(view)
    }

    override fun onBindViewHolder(holder: PlayerViewHolder, position: Int) {
        val player = players[position]
        holder.tvName.text = player.name
        holder.gender.text = player.gender

        if(holder.gender.text == "Male"){
            holder.imgIcon.setImageResource(R.drawable.male_icon)
            holder.profileImage.setImageResource(R.drawable.boy_profile)
        }else{
            holder.imgIcon.setImageResource(R.drawable.female_icon)
            holder.profileImage.setImageResource(R.drawable.girl_profile)

        }

        holder.btnDelete.setOnClickListener {
            onDeleteClick(player)
        }
    }

    override fun getItemCount(): Int =players.size

    fun setPlayers(players: List<Player>) {
        this.players.clear()
        this.players.addAll(players)
        notifyDataSetChanged()
    }



}