package dev.kyralabs.pingogram.core.domain.repository

/**
 * The UnifiedPush distributor apps installed on the phone (`foss` only, `docs/adr/0043-unifiedpush-for-foss.md`):
 * what the switch in Settings → Notifications offers to push through. `gms` binds none.
 */
interface PushDistributors {
    /** The installed distributors, Pingogram's own left out, each with the name the phone shows for it. */
    fun installed(): List<PushDistributor>
}

/** A distributor app: its [packageName] and the [label] the phone shows for it. */
data class PushDistributor(
    val packageName: String,
    val label: String,
)
