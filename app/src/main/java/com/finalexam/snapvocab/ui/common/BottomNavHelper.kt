package com.finalexam.snapvocab.ui.common

import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.finalexam.snapvocab.R
import com.google.android.material.bottomnavigation.BottomNavigationView

object BottomNavHelper {

    /**
     * Gắn hành vi cho thanh điều hướng dưới.
     * Luôn trả về false để mục đang chọn không đổi (mỗi tab là một Activity riêng).
     */
    fun setup(activity: AppCompatActivity, nav: BottomNavigationView, selectedId: Int) {
        nav.selectedItemId = selectedId
        nav.setOnItemSelectedListener { item ->
            if (item.itemId != selectedId) {
                when (item.itemId) {
                    R.id.nav_home -> activity.startActivity(Nav.home(activity))
                    R.id.nav_decks -> activity.startActivity(Nav.decks(activity))
                    R.id.nav_scan -> activity.startActivity(Nav.scan(activity))
                    R.id.nav_review -> activity.startActivity(Nav.review(activity))
                    R.id.nav_profile -> Toast.makeText(
                        activity, "Hồ sơ cá nhân sẽ có ở bản sau", Toast.LENGTH_SHORT
                    ).show()
                }
            }
            false
        }
        nav.setOnItemReselectedListener { }
    }
}
