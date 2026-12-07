package com.finalexam.snapvocab.ui.home

import android.content.Intent
import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.finalexam.snapvocab.R
import com.finalexam.snapvocab.databinding.ActivityHomeBinding
import com.finalexam.snapvocab.ui.auth.UserSession
import com.finalexam.snapvocab.ui.common.Nav
import com.finalexam.snapvocab.ui.common.Tab
import com.finalexam.snapvocab.ui.common.TabHost
import com.finalexam.snapvocab.ui.common.WordCheckCoordinator
import com.finalexam.snapvocab.ui.deck.DeckListFragment
import com.finalexam.snapvocab.ui.review.ReviewFragment

/**
 * Màn chính có thanh điều hướng dưới.
 * Trang chủ / Sổ từ / Ôn tập là 3 Fragment nằm sẵn trong màn này, bấm tab chỉ ẩn/hiện Fragment
 * (không mở chồng Activity), nên mỗi tab giữ nguyên trạng thái khi quay lại.
 * Back ở tab khác -> về Trang chủ; Back ở Trang chủ -> thoát app.
 */
class HomeActivity : AppCompatActivity(), TabHost {

    private lateinit var binding: ActivityHomeBinding
    private var currentTab = Tab.HOME

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Chưa đăng nhập và không ở chế độ Khách -> sang màn đăng nhập
        if (!UserSession.hasSession) {
            startActivity(Nav.login(this))
            finish()
            return
        }

        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (savedInstanceState == null) {
            // Tạo sẵn cả 3 tab một lần, chỉ hiện Trang chủ
            val tx = supportFragmentManager.beginTransaction().setReorderingAllowed(true)
            Tab.entries.forEach { tab ->
                val fragment = createFragment(tab)
                tx.add(R.id.tabContainer, fragment, tab.name)
                if (tab != Tab.HOME) tx.hide(fragment)
            }
            tx.commitNow()
        } else {
            currentTab = savedInstanceState.getString(KEY_TAB)?.let { Tab.valueOf(it) } ?: Tab.HOME
        }

        val nav = binding.bottomNav.root
        nav.selectedItemId = menuIdOf(currentTab)
        nav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> showTab(Tab.HOME)
                R.id.nav_decks -> showTab(Tab.DECKS)
                R.id.nav_review -> showTab(Tab.REVIEW)
                R.id.nav_scan -> {
                    startActivity(Nav.scan(this))
                    return@setOnItemSelectedListener false // giữ nguyên tab đang chọn
                }
                R.id.nav_profile -> {
                    startActivity(Nav.profile(this))
                    return@setOnItemSelectedListener false // giữ nguyên tab đang chọn
                }
            }
            true
        }
        nav.setOnItemReselectedListener { /* đang ở tab này rồi, không làm gì */ }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (currentTab != Tab.HOME) selectTab(Tab.HOME) else finish()
            }
        })

        handleTabIntent(intent)
        // Mở app: kiểm tra các từ còn đang chờ (nếu có)
        WordCheckCoordinator.onAppOpened()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleTabIntent(intent)
    }

    /** Màn khác (vd Quiz -> "Về trang chủ") có thể yêu cầu mở một tab cụ thể */
    private fun handleTabIntent(intent: Intent?) {
        val tab = intent?.getStringExtra(Nav.EXTRA_TAB)?.let { runCatching { Tab.valueOf(it) }.getOrNull() }
        if (tab != null) selectTab(tab)
    }

    override fun selectTab(tab: Tab) {
        // Đổi mục đang chọn -> listener ở trên sẽ gọi showTab()
        binding.bottomNav.root.selectedItemId = menuIdOf(tab)
    }

    private fun showTab(tab: Tab) {
        val fm = supportFragmentManager
        val tx = fm.beginTransaction().setReorderingAllowed(true)
        Tab.entries.forEach { t ->
            val fragment = fm.findFragmentByTag(t.name) ?: createFragment(t).also { tx.add(R.id.tabContainer, it, t.name) }
            if (t == tab) tx.show(fragment) else tx.hide(fragment)
        }
        tx.commit()
        currentTab = tab
    }

    private fun createFragment(tab: Tab): Fragment = when (tab) {
        Tab.HOME -> HomeFragment()
        Tab.DECKS -> DeckListFragment()
        Tab.REVIEW -> ReviewFragment()
    }

    private fun menuIdOf(tab: Tab) = when (tab) {
        Tab.HOME -> R.id.nav_home
        Tab.DECKS -> R.id.nav_decks
        Tab.REVIEW -> R.id.nav_review
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_TAB, currentTab.name)
    }

    companion object {
        private const val KEY_TAB = "currentTab"
    }
}
