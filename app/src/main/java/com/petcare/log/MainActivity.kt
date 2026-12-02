
package com.petcare.log

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.petcare.log.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var petAdapter: PetListAdapter

    private var petListener: ValueEventListener? = null
    private var listeningUid: String? = null

    private val auth: FirebaseAuth by lazy {
        FirebaseAuth.getInstance()
    }

    companion object {
        const val EXTRA_PET_ID = "petId"
    }

    // ON CREATE
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val user = auth.currentUser

        if (user == null) {
            openLogin()
            return
        }

        // WELCOME MESSAGE
        val username = user.displayName
            ?: user.email?.substringBefore("@")
            ?: "Pet Parent"

        binding.greeting.text = "Hi, $username!"

        // PET RECYCLER VIEW
        petAdapter = PetListAdapter { petId ->

            val intent = Intent(
                this,
                PetDetailsActivity::class.java
            )

            intent.putExtra(EXTRA_PET_ID, petId)
            startActivity(intent)
        }

        binding.petList.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = petAdapter
            isNestedScrollingEnabled = false
        }

        // ADD PET BUTTON
        binding.fabAdd.setOnClickListener {
            startActivity(
                Intent(this, AddEditPetActivity::class.java)
            )
        }

        // LOGOUT BUTTON
        binding.logoutButton.setOnClickListener {
            showLogoutDialog()
        }

        showLoading()
    }

    // LOGOUT CONFIRMATION DIALOG
    private fun showLogoutDialog() {

        AlertDialog.Builder(this)
            .setTitle("Log Out")
            .setMessage(
                "Are you sure you want to log out of PetCareLog?"
            )
            .setPositiveButton("Log Out") { _, _ ->

                // REMOVE FIREBASE LISTENER
                removePetListener()

                // SIGN OUT
                auth.signOut()

                Toast.makeText(
                    this,
                    "Logged out successfully",
                    Toast.LENGTH_SHORT
                ).show()

                // OPEN LOGIN SCREEN
                openLogin()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // OPEN LOGIN SCREEN
    private fun openLogin() {

        val intent = Intent(
            this,
            LoginActivity::class.java
        )

        intent.flags =
            Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK

        startActivity(intent)
        finish()
    }

    // LOAD PETS WHEN ACTIVITY STARTS
    override fun onStart() {
        super.onStart()

        val uid = auth.currentUser?.uid ?: return

        // PREVENT DUPLICATE LISTENERS
        removePetListener()

        listeningUid = uid

        val listener = object : ValueEventListener {

            override fun onDataChange(snapshot: DataSnapshot) {

                val pets = mutableListOf<Pair<String, Pet>>()

                for (child in snapshot.children) {

                    val pet = child.getValue(Pet::class.java)

                    if (pet != null) {
                        pets.add(child.key.orEmpty() to pet)
                    }
                }

                petAdapter.updatePets(pets)

                binding.progress.visibility = View.GONE

                val isEmpty = pets.isEmpty()

                binding.emptyState.visibility =
                    if (isEmpty) View.VISIBLE else View.GONE

                binding.petList.visibility =
                    if (isEmpty) View.GONE else View.VISIBLE
            }

            override fun onCancelled(error: DatabaseError) {

                binding.progress.visibility = View.GONE

                Toast.makeText(
                    this@MainActivity,
                    "Unable to load pets: ${error.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        petListener = listener

        petsRef(uid).addValueEventListener(listener)
    }

    // REMOVE LISTENER WHEN ACTIVITY STOPS
    override fun onStop() {
        removePetListener()
        super.onStop()
    }

    // REMOVE FIREBASE PET LISTENER
    private fun removePetListener() {

        val listener = petListener
        val uid = listeningUid

        if (listener != null && uid != null) {
            petsRef(uid).removeEventListener(listener)
        }

        petListener = null
        listeningUid = null
    }

    // LOADING INDICATOR
    private fun showLoading() {
        binding.progress.visibility = View.VISIBLE
        binding.emptyState.visibility = View.GONE
    }

    // PET LIST ADAPTER
    private inner class PetListAdapter(
        private val onPetClick: (String) -> Unit
    ) : RecyclerView.Adapter<PetListAdapter.PetViewHolder>() {

        private val pets = mutableListOf<Pair<String, Pet>>()

        fun updatePets(newPets: List<Pair<String, Pet>>) {
            pets.clear()
            pets.addAll(newPets)
            notifyDataSetChanged()
        }

        inner class PetViewHolder(
            val card: MaterialCardView
        ) : RecyclerView.ViewHolder(card)

        override fun onCreateViewHolder(
            parent: android.view.ViewGroup,
            viewType: Int
        ): PetViewHolder {

            val card = MaterialCardView(this@MainActivity).apply {

                layoutParams = RecyclerView.LayoutParams(
                    RecyclerView.LayoutParams.MATCH_PARENT,
                    RecyclerView.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = 12
                }

                radius = 20f
                cardElevation = 2f
                setCardBackgroundColor(0xFFFFFFFF.toInt())
                isClickable = true
                isFocusable = true
            }

            val container = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(20, 18, 20, 18)
                gravity = Gravity.CENTER_VERTICAL
            }

            val name = TextView(this@MainActivity).apply {
                textSize = 18f
                setTextColor(0xFF244F3A.toInt())
                setTypeface(
                    null,
                    android.graphics.Typeface.BOLD
                )
            }

            val details = TextView(this@MainActivity).apply {
                textSize = 13f
                setTextColor(0xFF829080.toInt())
                setPadding(0, 6, 0, 0)
            }

            container.addView(name)
            container.addView(details)
            card.addView(container)

            return PetViewHolder(card)
        }

        override fun onBindViewHolder(
            holder: PetViewHolder,
            position: Int
        ) {

            val (id, pet) = pets[position]

            val container =
                holder.card.getChildAt(0) as LinearLayout

            val name = container.getChildAt(0) as TextView
            val details = container.getChildAt(1) as TextView

            name.text = pet.name
            details.text = "${pet.type} • ${pet.age} years old"

            holder.card.setOnClickListener {
                onPetClick(id)
            }
        }

        override fun getItemCount(): Int = pets.size
    }
}
