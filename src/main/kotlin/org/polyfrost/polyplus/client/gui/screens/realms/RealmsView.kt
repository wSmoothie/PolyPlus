package org.polyfrost.polyplus.client.gui.screens.realms

//? if > 1.8.9 {
import com.mojang.realmsclient.RealmsAvailability
import com.mojang.realmsclient.dto.PendingInvite
import com.mojang.realmsclient.dto.RealmsServer
import com.mojang.realmsclient.dto.RealmsServerPlayerLists
import java.util.UUID

/** What the Realms page shows. The defaults suit setup's picture of it, where nothing is going on and no button acts */
internal interface RealmsView {
    val availability: RealmsAvailability.Result?
    val servers: List<RealmsServer>?
    val onlinePlayers: RealmsServerPlayerLists? get() = null
    val inviteCount: Int get() = 0
    val trialAvailable: Boolean get() = false
    val newsLink: RealmsLink? get() = null
    val unreadNews: Boolean get() = false
    val notices: List<RealmsNotice> get() = emptyList()
    val slow: Boolean get() = false
    val tab: RealmsTab get() = RealmsTab.Realms
    val invites: List<PendingInvite>? get() = null
    val invitesFailed: Boolean get() = false
    val inviteProblem: String? get() = null
    val answering: Set<String> get() = emptySet()
    var leaving: RealmsServer?

    fun isMine(server: RealmsServer): Boolean
    fun recheck() = Unit
    fun openAvailabilityDetails() = Unit
    fun refresh() = Unit
    fun selectTab(next: RealmsTab) = Unit
    fun play(server: RealmsServer) = Unit
    fun configure(server: RealmsServer) = Unit
    fun invite(server: RealmsServer) = Unit
    fun setUp(server: RealmsServer) = Unit
    fun renew(server: RealmsServer) = Unit
    fun leave(server: RealmsServer) = Unit
    fun buy() = Unit
    fun joinWithCode() = Unit
    fun openNews() = Unit
    fun openNotice(notice: RealmsNotice) = Unit
    fun dismissNotice(id: UUID) = Unit
    fun loadInvites() = Unit
    fun answer(invite: PendingInvite, accept: Boolean) = Unit
}
//?}
