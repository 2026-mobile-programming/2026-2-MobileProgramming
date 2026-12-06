package edu.sswu.jjanchall.ui.challenge

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import edu.sswu.jjanchall.databinding.ItemChallengeBinding

// 화면에 표시할 챌린지 카드 데이터
data class ChallengeCardUiModel(
    val id: String,
    val title: String,
    val dDay: String,
    val completedDays: Int,
    val targetDays: Int,
    val progressText: String,
    val participantsText: String,
    // 내가 만든 챌린지인지 (수정·삭제 메뉴 표시용)
    val isOwner: Boolean = false
)

// 챌린지 목록 Adapter
class ChallengeAdapter(
    items: List<ChallengeCardUiModel>,
    private val onChallengeClick: (ChallengeCardUiModel) -> Unit
) : RecyclerView.Adapter<ChallengeAdapter.ChallengeViewHolder>() {

    private val items = items.toMutableList()

    // 카드를 꾹 눌렀을 때 (수정·삭제·나가기 메뉴)
    var onChallengeLongClick: ((ChallengeCardUiModel, android.view.View) -> Unit)? = null


    // 카드 하나의 View를 관리
    class ChallengeViewHolder(
        val binding: ItemChallengeBinding
    ) : RecyclerView.ViewHolder(binding.root)

    // 카드 레이아웃 생성
    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): ChallengeViewHolder {

        val binding = ItemChallengeBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )

        return ChallengeViewHolder(binding)
    }

    // 각 카드에 데이터 표시
    override fun onBindViewHolder(
        holder: ChallengeViewHolder,
        position: Int
    ) {
        val item = items[position]
        val binding = holder.binding

        binding.tvChallengeName.text = item.title
        binding.tvChallengeDday.text = item.dDay

        binding.pbChallengeProgress.max =
            item.targetDays.coerceAtLeast(1)

        binding.pbChallengeProgress.progress =
            item.completedDays.coerceIn(
                0,
                item.targetDays.coerceAtLeast(1)
            )

        binding.tvChallengeProgress.text = item.progressText
        binding.tvChallengeParticipants.text = item.participantsText

        // 챌린지 카드 클릭 이벤트
        binding.root.setOnClickListener {
            onChallengeClick(item)
        }

        // 챌린지 카드 꾹 누르기
        binding.root.setOnLongClickListener { view ->
            onChallengeLongClick?.invoke(item, view)
            onChallengeLongClick != null
        }
    }

    // 전체 챌린지 카드 개수
    override fun getItemCount(): Int = items.size

    // Firestore에서 조회한 참여 인원수 반영
    fun updateParticipantCount(
        challengeId: String,
        count: Long
    ) {
        val index = items.indexOfFirst {
            it.id == challengeId
        }

        if (index == -1) return

        items[index] = items[index].copy(
            participantsText = "참여 ${count}명"
        )

        notifyItemChanged(index)
    }

}
