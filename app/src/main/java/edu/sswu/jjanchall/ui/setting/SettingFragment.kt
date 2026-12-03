package edu.sswu.jjanchall.ui.setting

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import edu.sswu.jjanchall.R
import edu.sswu.jjanchall.data.auth.AccountDeleter
import edu.sswu.jjanchall.data.auth.AuthRepository
import edu.sswu.jjanchall.data.local.BudgetPreferences
import edu.sswu.jjanchall.data.local.SettingPreferences
import edu.sswu.jjanchall.databinding.DialogDeleteAccountBinding
import edu.sswu.jjanchall.databinding.FragmentSettingBinding
import edu.sswu.jjanchall.service.ReminderService
import edu.sswu.jjanchall.ui.login.LoginActivity
import edu.sswu.jjanchall.ui.web.WebViewActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.text.NumberFormat
import java.util.Locale

/** SETTING-01 설정 탭 */
class SettingFragment : Fragment() {

    private var _binding: FragmentSettingBinding? = null
    private val binding get() = _binding!!

    private lateinit var authRepository: AuthRepository
    private lateinit var settingPrefs: SettingPreferences

    private val notificationPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                updateDailyReminder(true)
            } else {
                updateDailyReminder(false)

                if (isAdded) {
                    Toast.makeText(
                        requireContext(),
                        "알림 권한이 필요합니다.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentSettingBinding.inflate(
            inflater,
            container,
            false
        )
        return binding.root
    }

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        authRepository = AuthRepository(requireContext())
        settingPrefs = SettingPreferences(requireContext())

        binding.header.tvHeaderTitle.setText(R.string.setting_title)

        bindProfile()
        bindSwitches()

        binding.rowMonthlyBudget.setOnClickListener {
            startActivity(
                BudgetActivity.newIntent(requireContext())
            )
        }

        binding.rowAiReport.setOnClickListener {
            startActivity(Intent(requireContext(), AiReportActivity::class.java))
        }

        binding.rowCategory.setOnClickListener {
            startActivity(
                CategoryManagementActivity.newIntent(requireContext())
            )
        }

        binding.rowHelp.setOnClickListener {
            startActivity(WebViewActivity.newIntent(requireContext(), R.string.setting_help, WebViewActivity.URL_HELP))
        }
        binding.rowPrivacy.setOnClickListener {
            startActivity(WebViewActivity.newIntent(requireContext(), R.string.setting_privacy, WebViewActivity.URL_PRIVACY))
        }

        binding.rowDeleteAccount.setOnClickListener {
            showDeleteAccountDialog()
        }

        binding.btnLogout.setOnClickListener {
            showLogoutDialog()
        }
    }

    // 예산 화면에서 돌아오면 저장된 예산 다시 표시
    override fun onResume() {
        super.onResume()
        showBudget()
    }

    private fun showBudget() {
        val budget = BudgetPreferences(
            requireContext()
        ).monthlyBudget

        binding.tvBudgetValue.text = if (budget > 0) {
            NumberFormat.getNumberInstance(
                Locale.KOREA
            ).format(budget) + getString(
                R.string.expense_amount_unit
            )
        } else {
            getString(R.string.setting_budget_unset)
        }
    }

    private fun bindProfile() {
        val nickname = authRepository.currentNickname.orEmpty()

        binding.tvNickname.text = nickname
        binding.tvEmail.text = authRepository.currentEmail.orEmpty()
        binding.tvAvatar.text = nickname.take(1)
    }

    private fun bindSwitches() {
        // 저장된 값을 먼저 넣고 나서 리스너를 달아야 화면을 열 때 저장이 다시 일어나지 않아요
        binding.switchBudgetAlert.isChecked =
            settingPrefs.budgetAlert

        binding.switchDailyReminder.isChecked =
            settingPrefs.dailyReminder

        binding.switchAutoLogin.isChecked =
            authRepository.autoLogin

        binding.switchBudgetAlert.setOnCheckedChangeListener {
                _, checked ->
            settingPrefs.budgetAlert = checked
        }

        binding.switchDailyReminder.setOnCheckedChangeListener {
                _, checked ->
            if (checked) {
                enableDailyReminder()
            } else {
                updateDailyReminder(false)
            }
        }

        binding.switchAutoLogin.setOnCheckedChangeListener {
                _, checked ->
            authRepository.autoLogin = checked
        }
    }

    private fun enableDailyReminder() {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(
                Manifest.permission.POST_NOTIFICATIONS
            )
        } else {
            updateDailyReminder(true)
        }
    }

    private fun updateDailyReminder(enabled: Boolean) {
        if (!isAdded) return

        settingPrefs.dailyReminder = enabled

        val action = if (enabled) {
            ReminderService.ACTION_ENABLE
        } else {
            ReminderService.ACTION_DISABLE
        }

        val serviceIntent = Intent(
            requireContext(),
            ReminderService::class.java
        ).apply {
            this.action = action
        }

        requireContext().startService(serviceIntent)

        // 알림 권한 요청 결과에 따라 스위치 상태를 맞춤
        _binding?.let { currentBinding ->
            currentBinding.switchDailyReminder
                .setOnCheckedChangeListener(null)

            currentBinding.switchDailyReminder.isChecked = enabled

            currentBinding.switchDailyReminder
                .setOnCheckedChangeListener { _, checked ->
                    if (checked) {
                        enableDailyReminder()
                    } else {
                        updateDailyReminder(false)
                    }
                }
        }
    }

    private fun showLogoutDialog() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.setting_logout_title)
            .setMessage(R.string.setting_logout_message)
            .setNegativeButton(R.string.common_cancel, null)
            .setPositiveButton(R.string.setting_logout) {
                    _, _ ->
                logout()
            }
            .show()
    }

    // 계정 삭제: 비밀번호를 다시 입력받아 확인한 뒤 삭제
    private fun showDeleteAccountDialog() {
        val dialogBinding = DialogDeleteAccountBinding.inflate(layoutInflater)
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.setting_delete_account_title)
            .setMessage(R.string.setting_delete_account_message)
            .setView(dialogBinding.root)
            .setNegativeButton(R.string.common_cancel, null)
            .setPositiveButton(R.string.setting_delete_account_confirm, null)
            .create()

        dialog.setOnShowListener {
            val deleteButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            deleteButton.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_danger))
            // 오류가 나도 창이 닫히지 않도록 직접 처리
            deleteButton.setOnClickListener {
                val password = dialogBinding.etPassword.text?.toString().orEmpty()
                if (password.isEmpty()) {
                    dialogBinding.tilPassword.error = getString(R.string.setting_delete_account_empty)
                    return@setOnClickListener
                }
                dialogBinding.tilPassword.error = null
                deleteButton.isEnabled = false
                dialog.setCancelable(false)
                Toast.makeText(requireContext(), R.string.setting_delete_account_progress, Toast.LENGTH_SHORT).show()

                AccountDeleter(requireContext()).delete(password) { result ->
                    if (!isAdded) return@delete
                    when (result) {
                        is AuthRepository.Result.Success -> {
                            dialog.dismiss()
                            Toast.makeText(requireContext(), R.string.setting_delete_account_done, Toast.LENGTH_LONG).show()
                            moveToLogin()
                        }
                        is AuthRepository.Result.Failure -> {
                            deleteButton.isEnabled = true
                            dialog.setCancelable(true)
                            dialogBinding.tilPassword.error = getString(result.error.messageRes)
                        }
                    }
                }
            }
        }
        dialog.show()
    }

    private fun logout() {
        authRepository.logout()
        moveToLogin()
    }

    private fun moveToLogin() {
        val intent = Intent(
            requireContext(),
            LoginActivity::class.java
        ).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK
        )

        startActivity(intent)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
