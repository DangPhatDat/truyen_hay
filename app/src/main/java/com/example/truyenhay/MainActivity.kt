package com.example.truyenhay

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.navigation.NavController
import androidx.navigation.findNavController
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.setupWithNavController
import com.example.truyenhay.data.repository.AuthRepository
import com.example.truyenhay.databinding.ActivityMainBinding
import com.example.truyenhay.ui.auth.LoginActivity
import com.example.truyenhay.ui.import.ImportActivity
import com.example.truyenhay.ui.settings.SettingsActivity
import com.example.truyenhay.util.NetworkUtils
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.security.ProviderInstaller
import com.google.android.material.bottomnavigation.BottomNavigationView
import androidx.lifecycle.lifecycleScope
import androidx.core.view.WindowCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import kotlinx.coroutines.launch
import org.conscrypt.Conscrypt
import java.security.Security

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val authRepository = AuthRepository()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Buộc sử dụng Conscrypt làm Nhà cung cấp Bảo mật chính
        try {
            Security.insertProviderAt(Conscrypt.newProvider(), 1)
            Log.d("MainActivity", "Đã cài đặt Nhà cung cấp Bảo mật Conscrypt")
        } catch (e: Exception) {
            Log.e("MainActivity", "Cài đặt Conscrypt thất bại", e)
            
            // Chỉ quay lại Nhà cung cấp GMS nếu cài đặt Conscrypt thất bại
            try {
                ProviderInstaller.installIfNeeded(this)
            } catch (t: Throwable) {
                Log.e("MainActivity", "GMS ProviderInstaller thất bại", t)
            }
        }

        WindowCompat.setDecorFitsSystemWindows(window, false)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.appBar) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.updatePadding(top = systemBars.top)
            insets
        }

        ViewCompat.setOnApplyWindowInsetsListener(binding.navView) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(bottom = systemBars.bottom)
            insets
        }

        val navView: BottomNavigationView = binding.navView

        val navHostFragment = supportFragmentManager.findFragmentById(R.id.nav_host_fragment_activity_main) as androidx.navigation.fragment.NavHostFragment
        val navController = navHostFragment.navController
        
        navView.setupWithNavController(navController)
        binding.navDrawerView.setupWithNavController(navController)

        checkNetworkStatus()
        setupSharedToolbar(navController)

        binding.navDrawerView.setNavigationItemSelectedListener { menuItem ->
            when (menuItem.itemId) {
                R.id.navigation_import -> {
                    startActivity(Intent(this, ImportActivity::class.java))
                    binding.drawerLayout.closeDrawer(GravityCompat.START)
                    true
                }
                R.id.navigation_settings -> {
                    startActivity(Intent(this, SettingsActivity::class.java))
                    binding.drawerLayout.closeDrawer(GravityCompat.START)
                    true
                }
                R.id.navigation_logout -> {
                    lifecycleScope.launch {
                        authRepository.logout(this@MainActivity)
                        val intent = Intent(this@MainActivity, LoginActivity::class.java)
                        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        startActivity(intent)
                        finish()
                    }
                    true
                }
                else -> {
                    val handled = androidx.navigation.ui.NavigationUI.onNavDestinationSelected(menuItem, navController)
                    if (handled) binding.drawerLayout.closeDrawer(GravityCompat.START)
                    handled
                }
            }
        }
    }

    private fun checkNetworkStatus() {
        val isOnline = NetworkUtils.isInternetAvailable(this)
        val wasOffline = binding.tvOfflineBanner.visibility == View.VISIBLE
        binding.tvOfflineBanner.visibility = if (isOnline) View.GONE else View.VISIBLE
        
        if (isOnline && wasOffline) {
            // Đã có mạng trở lại, đồng bộ hồ sơ
            syncProfile()
        }
    }

    private fun syncProfile() {
        val uid = authRepository.getCurrentUser()?.uid ?: return
        lifecycleScope.launch {
            authRepository.getUserProfile(uid, this@MainActivity)
        }
    }

    override fun onResume() {
        super.onResume()
        checkNetworkStatus()
    }

    private fun setupSharedToolbar(navController: NavController) {
        binding.btnMenu.setOnClickListener {
            openDrawer()
        }

        binding.btnToolbarSearch.setOnClickListener {
            navController.navigate(R.id.navigation_search)
        }

        binding.btnToolbarNotifications.setOnClickListener {
            Toast.makeText(this, getString(R.string.msg_notification_developing), Toast.LENGTH_SHORT).show()
        }

        navController.addOnDestinationChangedListener { _, destination, _ ->
            when (destination.id) {
                R.id.navigation_home -> {
                    binding.tvAppTitle.text = getString(R.string.app_name)
                    binding.btnToolbarSearch.visibility = View.VISIBLE
                    binding.btnToolbarNotifications.visibility = View.VISIBLE
                }
                R.id.navigation_search -> {
                    binding.tvAppTitle.text = getString(R.string.title_search)
                    binding.btnToolbarSearch.visibility = View.GONE
                    binding.btnToolbarNotifications.visibility = View.GONE
                }
                R.id.navigation_bookshelf -> {
                    binding.tvAppTitle.text = getString(R.string.title_bookshelf)
                    binding.btnToolbarSearch.visibility = View.VISIBLE
                    binding.btnToolbarNotifications.visibility = View.GONE
                }
                R.id.navigation_history -> {
                    binding.tvAppTitle.text = getString(R.string.title_history)
                    binding.btnToolbarSearch.visibility = View.GONE
                    binding.btnToolbarNotifications.visibility = View.GONE
                }
                R.id.navigation_profile -> {
                    binding.tvAppTitle.text = getString(R.string.title_profile)
                    binding.btnToolbarSearch.visibility = View.GONE
                    binding.btnToolbarNotifications.visibility = View.GONE
                }
                else -> {
                    binding.tvAppTitle.text = destination.label
                    binding.btnToolbarSearch.visibility = View.GONE
                    binding.btnToolbarNotifications.visibility = View.GONE
                }
            }
        }
    }

    fun openDrawer() {
        binding.drawerLayout.openDrawer(GravityCompat.START)
    }
}
