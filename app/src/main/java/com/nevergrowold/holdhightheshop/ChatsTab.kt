package com.nevergrowold.holdhightheshop

import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import com.nevergrowold.holdhightheshop.data.ChatThread
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Dynamic per-listing Chats tab hosted inside [MainActivity].
 * Renders real conversations for the signed-in student with role filters,
 * live search, unread dots, and per-listing context badges.
 */
internal class ChatsTab(
    private val activity: MainActivity,
    val root: View,
) {
    private val header: View = root.findViewById(R.id.headerArea)
    private val headerBaseTop: Int = header.paddingTop
    private val listContainer: LinearLayout = root.findViewById(R.id.chatsList)
    private val search: EditText = root.findViewById(R.id.inputChatSearch)

    /** 0 = All, 1 = Buying & borrowing, 2 = Selling & lending, 3 = Swaps. */
    private var roleFilter = 0

    /** Completed tab's own pills: 0 = All, 1 = Buying & borrowing, 2 = Selling & lending, 3 = Swapping. */
    private var completedFilter = 0

    /** False = Active chats, true = Completed (closed) chats. */
    private var showCompleted = false
    private var shownCompleted: Boolean? = null

    init {
        PullToRefresh.install(root.findViewById(R.id.pullToRefresh), activity)
        bindRoleChips()
        bindCompletedChips()
        root.findViewById<View>(R.id.chatTabActive).setOnClickListener { selectTab(completed = false, from = it) }
        root.findViewById<View>(R.id.chatTabCompleted).setOnClickListener { selectTab(completed = true, from = it) }
        refresh()

        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) = render(animate = false)
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        search.setOnEditorActionListener { v, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard(v)
                true
            } else {
                false
            }
        }
    }

    fun applyTopInset(top: Int) {
        header.updatePadding(top = headerBaseTop + top)
    }

    fun refresh() = render(animate = false)

    fun onHide() {
        if (search.hasFocus()) {
            hideKeyboard(search)
            search.clearFocus()
        }
    }

    fun toggleSearch(view: View) {
        Motion.tick(view)
        val content = root.findViewById<ViewGroup>(R.id.chatsContent)
        Motion.layoutTransition(content, durationMs = 200L)
        val bar = root.findViewById<View>(R.id.chatSearchBar)
        if (bar.isVisible) {
            search.setText("")
            hideKeyboard(search)
            bar.isVisible = false
        } else {
            bar.isVisible = true
            showKeyboard(search)
        }
    }

    private fun bindRoleChips() {
        Choice.chips(
            listOf(
                root.findViewById(R.id.chatFilterAll),
                root.findViewById(R.id.chatFilterGetting),
                root.findViewById(R.id.chatFilterGiving),
                root.findViewById(R.id.chatFilterSwaps),
            ),
            roleFilter,
        ) {
            roleFilter = it
            render(animate = true)
        }
    }

    private fun bindCompletedChips() {
        Choice.chips(
            listOf(
                root.findViewById(R.id.completedFilterAll),
                root.findViewById(R.id.completedFilterGetting),
                root.findViewById(R.id.completedFilterGiving),
                root.findViewById(R.id.completedFilterSwaps),
            ),
            completedFilter,
        ) {
            completedFilter = it
            render(animate = true)
        }
    }

    /** Opens the Completed tab (e.g. from a closed chat's banner). */
    fun showCompletedTab() = selectTab(completed = true, from = null)

    private fun selectTab(completed: Boolean, from: View?) {
        if (completed == showCompleted && shownCompleted != null) return
        from?.let { Motion.tick(it) }
        showCompleted = completed
        render(animate = true)
    }

    /** Underline, label colours and pill rows for the Active / Completed switch. */
    private fun bindTabs(activeCount: Int, completedCount: Int) {
        val bars = listOf<View>(root.findViewById(R.id.chatTabActiveBar), root.findViewById(R.id.chatTabCompletedBar))
        val labels = listOf<TextView>(root.findViewById(R.id.chatTabActiveLabel), root.findViewById(R.id.chatTabCompletedLabel))
        val selected = if (showCompleted) 1 else 0
        val previous = shownCompleted?.let { if (it) 1 else 0 }
        val changed = previous != null && previous != selected
        shownCompleted = showCompleted

        labels.forEachIndexed { index, label ->
            val color = activity.getColor(if (index == selected) R.color.uc_green else R.color.text_secondary)
            Motion.textColor(label, color, changed)
            if (!changed) {
                if (index == selected) bars[index].setBackgroundResource(R.drawable.bg_tab_active)
                else bars[index].setBackgroundColor(android.graphics.Color.TRANSPARENT)
            }
        }
        if (changed && previous != null) {
            Motion.slideIndicator(root.findViewById(R.id.chatTabs), bars[previous], bars[selected], R.drawable.bg_tab_active)
        }
        Motion.rollText(root.findViewById(R.id.chatTabActiveCount), activeCount.toString())
        Motion.rollText(root.findViewById(R.id.chatTabCompletedCount), completedCount.toString())
        root.findViewById<View>(R.id.chatActiveFilters).isVisible = !showCompleted
        root.findViewById<View>(R.id.chatCompletedFilters).isVisible = showCompleted
    }

    private fun render(animate: Boolean) {
        if (animate) Motion.layoutTransition(root.findViewById(R.id.chatsContent), durationMs = 200L)
        val myUid = UserState.currentUid
        val q = search.text.toString().trim().lowercase()
        val allThreads = UserState.chatThreads()

        // A finished deal closes its chat: it leaves Active and is listed only under Completed.
        val dealByThread = allThreads.associate { it.threadId to UserState.completedDealFor(it) }
        val activeThreads = allThreads.filter { dealByThread[it.threadId] == null }
        val completedThreads = allThreads
            .filter { dealByThread[it.threadId] != null }
            .sortedByDescending { dealByThread[it.threadId]?.finishedMillis ?: 0L }
        bindTabs(activeThreads.size, completedThreads.size)

        fun matchesSearch(thread: ChatThread): Boolean {
            if (q.isEmpty()) return true
            val title = Listings.byIdOrNull(thread.listingId)?.title.orEmpty()
                .ifBlank { dealByThread[thread.threadId]?.title.orEmpty() }
            return thread.partnerName(myUid).lowercase().contains(q) ||
                title.lowercase().contains(q) ||
                thread.lastMessagePreview.lowercase().contains(q)
        }

        val filtered = if (showCompleted) {
            completedThreads.filter { thread ->
                val deal = dealByThread[thread.threadId] ?: return@filter false
                val pillOk = when (completedFilter) {
                    1 -> deal.kind == Exchange.BOUGHT || deal.kind == Exchange.BORROWED
                    2 -> deal.kind == Exchange.SOLD || deal.kind == Exchange.LENT
                    3 -> deal.kind == Exchange.SWAPPED
                    else -> true
                }
                pillOk && matchesSearch(thread)
            }
        } else activeThreads.filter { thread ->
            val listing = Listings.byIdOrNull(thread.listingId)
            val isMine = thread.ownerUid == myUid
            val isSwap = listing?.isSwap == true
            val roleOk = when (roleFilter) {
                1 -> !isSwap && !isMine
                2 -> !isSwap && isMine
                3 -> isSwap
                else -> true
            }
            roleOk && matchesSearch(thread)
        }

        listContainer.removeAllViews()
        filtered.forEachIndexed { idx, thread ->
            val row = LayoutInflater.from(activity).inflate(R.layout.item_chat_row, listContainer, false)
            val partnerUid = thread.partnerUid(myUid)
            val partnerName = thread.partnerName(myUid).ifBlank { "UC Student" }
            val partnerProgram = thread.partnerProgram(myUid).ifBlank { "UC" }
            val partnerSeller = Listings.sellerByUid(partnerUid)
            val listing = Listings.byIdOrNull(thread.listingId)
            val unread = thread.isUnreadFor(myUid)

            Avatars.bind(
                row.findViewById(R.id.chatInitials),
                row.findViewById(R.id.chatAvatarPhoto),
                partnerSeller?.initials ?: UserState.UserProfile(name = partnerName).initials,
                partnerSeller?.avatarUri,
            )
            row.findViewById<View>(R.id.chatOnlineDot).isVisible = partnerSeller?.online == true
            row.findViewById<TextView>(R.id.chatPartnerName).text = partnerName

            val deal = dealByThread[thread.threadId]
            val badge = row.findViewById<TextView>(R.id.chatRoleBadge)
            if (deal != null) {
                // Closed chat: say what happened ("Bought", "Lent", ...) instead of the live role.
                activity.styleBadge(badge, ExchangeText.badge(activity, deal), deal.giving, deal.kind == Exchange.SWAPPED)
            } else if (listing != null) {
                activity.styleBadge(badge, Listings.role(activity, listing), Listings.isMine(listing), listing.isSwap)
            } else {
                badge.isVisible = false
            }

            val itemTitle = listing?.title ?: deal?.title
            row.findViewById<TextView>(R.id.chatListingMeta).text =
                if (itemTitle != null) "$partnerProgram \u2022 $itemTitle" else partnerProgram

            row.findViewById<TextView>(R.id.chatLastPreview).apply {
                text = thread.lastMessagePreview.ifBlank { "Tap to start chatting" }
                setTextColor(activity.getColor(if (unread) R.color.text_primary else R.color.text_secondary))
            }
            row.findViewById<TextView>(R.id.chatTime).text =
                formatThreadTime(deal?.finishedMillis ?: thread.lastMessageMillis)
            row.findViewById<View>(R.id.chatUnreadDot).isVisible = unread
            row.findViewById<View>(R.id.chatRowDivider).isVisible = idx < filtered.lastIndex

            row.findViewById<View>(R.id.chatRowBody).setOnClickListener {
                activity.openChatThread(thread.threadId, thread.listingId)
            }
            listContainer.addView(row)
        }

        val empty = root.findViewById<TextView>(R.id.chatsEmpty)
        empty.isVisible = filtered.isEmpty()
        empty.setText(
            when {
                showCompleted && completedThreads.isEmpty() -> R.string.chats_completed_empty
                showCompleted -> R.string.chats_completed_empty_filtered
                allThreads.isEmpty() -> R.string.chats_empty_new
                else -> R.string.chats_empty
            },
        )
    }

    private fun formatThreadTime(millis: Long): String {
        val diff = System.currentTimeMillis() - millis
        return when {
            diff < 60_000L -> activity.getString(R.string.msg_sent_now)
            Rentals.daysUntil(millis) == 0 -> SimpleDateFormat("h:mm a", Locale.US).format(millis)
            Rentals.daysUntil(millis) == -1 -> activity.getString(R.string.day_yesterday_label)
            else -> SimpleDateFormat("MMM d", Locale.US).format(millis)
        }
    }

    /** Legacy XML click hook kept safe for compatibility. */
    fun openThread(view: View) {
        val threadId = view.tag as? String ?: return
        activity.openChatThread(threadId)
    }
}
