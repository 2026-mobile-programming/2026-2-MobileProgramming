package edu.sswu.jjanchall.ui.challenge

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import edu.sswu.jjanchall.R
import edu.sswu.jjanchall.databinding.ItemChallengeCompletedBinding

// 끝난 챌린지 카드에 표시할 데이터
data class CompletedChallengeUiModel(
    val id: String,
    val title: String,
    val completedDays: Int,
    val targetDays: Int,
    val isSuccess: Boolean,
    // 내가 만든 챌린지인지 (삭제·나가기 메뉴 구분용)
    val isOwner: Boolean = false
)

// 끝난 챌린지 목록 Adapter
class CompletedChallengeAdapter(
    private val items: List<CompletedChallengeUiModel>,
    private val onChallengeClick: (CompletedChallengeUiModel) -> Unit
) : RecyclerView.Adapter<CompletedChallengeAdapter.ViewHolder>() {

    // 카드를 꾹 눌렀을 때 (삭제·나가기 메뉴)
    var onChallengeLongClick: ((CompletedChallengeUiModel, android.view.View) -> Unit)? = null

    class ViewHolder(
        val binding: ItemChallengeCompletedBinding
    ) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): ViewHolder {
        val binding = ItemChallengeCompletedBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]
        val binding = holder.binding
        val context = binding.root.context

        binding.tvCompletedChallengeName.text = item.title

        // 최종 무지출 일수 / 목표 일수
        binding.tvCompletedChallengeResult.text = context.getString(
            R.string.challenge_calendar_progress_format,
            item.completedDays,
            item.targetDays
        )

        // 성공이면 초록 배지, 실패면 회색 배지
        binding.tvCompletedChallengeBadge.apply {
            if (item.isSuccess) {
                setText(R.string.challenge_success)
                setBackgroundResource(R.drawable.bg_chip_success)
                setTextColor(ContextCompat.getColor(context, R.color.text_brand))
            } else {
                setText(R.string.challenge_fail)
                setBackgroundResource(R.drawable.bg_chip_muted)
                setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
            }
        }

        binding.root.setOnClickListener {
            onChallengeClick(item)
        }

        // 끝난 챌린지 카드 꾹 누르기
        binding.root.setOnLongClickListener { view ->
            onChallengeLongClick?.invoke(item, view)
            onChallengeLongClick != null
        }
    }

    override fun getItemCount(): Int = items.size
}
