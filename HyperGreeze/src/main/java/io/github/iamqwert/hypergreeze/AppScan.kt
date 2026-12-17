package io.github.iamqwert.hypergreeze

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager

/**
 * The apps page's package scan: which packages carry which push route, and the
 * row-level admission rules that go with it.
 */
internal object AppScan {

    /**
     * Google Play services. Spelled out once here because the UI needs the name
     * for two different questions and they must agree: the row is inert
     * ([EXEMPT_PACKAGES]) *and* it is listed as push-capable whatever its
     * Manifest holds ([scanPushSupport]).
     *
     * The hook side has its own private copy (`HookerSupport.GMS_PACKAGE_NAME`) in
     * the `system_server` process, which this one cannot reach into.
     */
    const val GMS_PACKAGE_NAME = "com.google.android.gms"

    /**
     * The packages the module is unconditionally exempt for — the same two
     * [Hooker] special-cases in `AllowlistGate.moduleAppliesTo`. Duplicated here
     * rather than shared because the hook side's copy is private to its own
     * companion and is loaded in `system_server`, a process this one cannot
     * reach into.
     *
     * They exist on the UI side only to decide that a row is inert. GMS is
     * always acted for whatever the allowlist holds, so offering a checkbox for
     * it would be offering a control that does nothing.
     */
    val EXEMPT_PACKAGES = setOf(
        GMS_PACKAGE_NAME,
        "com.google.android.gms.persistent"
    )

    /**
     * The service the MiPush SDK merges into the host Manifest. Its presence —
     * enabled or not — is the MiPush test: no device-wide query can see it (it
     * declares no intent-filter), so packages are asked one by one in
     * [FcmAppScan.declaresMiPushService], with disabled components included.
     */
    private const val MIPUSH_SERVICE_CLASS = "com.xiaomi.push.service.XMPushService"

    /** One package scan: which packages carry which push route. */
    class PushSupport {
        /** FCM-capable: packages the rule accepted (GMS always among them). */
        val fcm = HashSet<String>()

        /** Declares [MIPUSH_SERVICE_CLASS]. */
        val miPush = HashSet<String>()
    }

    /**
     * An app the user cannot remove: preinstalled on the system image.
     *
     * `FLAG_SYSTEM` alone is the whole test. An updated system app is still a
     * system app — updating it only replaces its APK under /data, and it stays
     * uninstallable; "uninstall updates" only takes it back to the factory
     * version. So `FLAG_UPDATED_SYSTEM_APP` is deliberately not excluded here.
     * Excluding it used to hide the contradiction, until the Play Store family
     * made it visible: Google Play services and Google Play Store are
     * preinstalled and update themselves, so they carried the flag and showed up
     * with system apps hidden — while the preinstalled apps the user never
     * touched stayed hidden. Treating "was updated" as "became a user app"
     * inverts what people expect this toggle to mean.
     */
    fun isSystemApp(ai: ApplicationInfo): Boolean {
        return (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
    }

    /**
     * Packages that look FCM-capable, scored by four independent Manifest
     * markers and then judged by one rule — with GMS carved out in front.
     *
     * Every marker is a device-wide intent query; the manifest declares these
     * actions and visibility filtering returns exactly the apps that answer to
     * them, so the candidate set is the union of the query results and no
     * permission is involved anywhere.
     *
     * 2. `com.google.firebase.iid.FirebaseInstanceIdReceiver` — an
     *    intent-filter action (`INSTANCE_ID_EVENT`) on the receiver.
     * 3. `com.google.firebase.MESSAGING_EVENT` — an intent-filter action,
     *    normally on the messaging service.
     * 4. `com.google.android.c2dm.intent.RECEIVE` — an intent-filter action,
     *    normally on the instance-id receiver.
     * 5. — tracked alongside ④ — the RECEIVE receiver resolving to Google's
     *    notifications-platform PushReceiver.
     *
     * The former marker 1 (the `FirebaseMessagingService` *class*, asked per
     * package) is gone with the permission-free rework: it never participated in
     * the rule below — ② alone and ③ alone are accepted, so any package that ①
     * would have pushed over the line already qualifies without it — and a class
     * shipped without any of the declared actions produces no query hit, leaving
     * nothing to ask.
     *
     * **GMS is included unconditionally, before and independently of the rule.**
     * It is the one package the screen exists for, and a list of "apps that
     * support push" with no Google Play services in it reads as a broken module
     * rather than as a strict filter. The SDK lets an app point `RECEIVE` at a
     * receiver of its own, so a client need not declare the components the rule
     * looks for, and on-device GMS did not turn up through them; the `<queries>`
     * entry naming the package makes the row resolvable regardless.
     *
     * **The rule, for everything else: any two of ②③④ is enough; ② or ③ alone
     * is also enough; ④ alone, and nothing at all, are out.**
     *
     * Why ② is not required: the SDK's public receiver expects a *custom*
     * receiver class to hand the message to, so an app can receive `RECEIVE`
     * without ever declaring `FirebaseInstanceIdReceiver`. Tying acceptance to ②
     * would drop such clients.
     *
     * Why ④ alone is out: the pre-Firebase c2dm era left bare `RECEIVE` actions
     * behind on components that have nothing to do with messaging
     * (`framework-res` still carries one on its factory-reset receiver, a
     * remote-wipe leftover). ② alone and ③ alone stay in because an app that
     * ships one of the SDK's own components is a client whether or not anything
     * else in its Manifest corroborates it.
     *
     * The actions are `HookerSupport`'s constants, and the module asks the same
     * questions in system_server (`ProcessCleanerHooks#declaresFcmComponent`) —
     * asking it the same way is the point. GMS is the one deliberate divergence
     * there too: the hook exempts it before asking any of this (see
     * `AllowlistGate.moduleAppliesTo`), so it never depends on the answer.
     */
    fun scanPushSupport(
        pm: PackageManager,
        onQueryError: (label: String, t: Throwable) -> Unit
    ): PushSupport {
        val support = PushSupport()
        // GMS is listed unconditionally, ahead of the rule below and regardless
        // of what its Manifest says. The check is a plain name test, not a
        // marker count.
        support.fcm.add(GMS_PACKAGE_NAME)
        // Markers 2, 3, 4 and 5, device-wide, queried by the shared scan
        // ([FcmAppScan]) — the exact code system_server runs when the auto-check
        // experiment evaluates a newly installed package, so the screen and the
        // hook cannot drift apart on what qualifies. Marker 5 tracks which
        // packages' RECEIVE receiver is Google's notifications-platform
        // PushReceiver — the entrypoint shape of Google's own apps, which ship
        // no Firebase SDK push component.
        val markers = FcmAppScan.queryMarkers(pm, onQueryError)
        // The candidate set: everything at least one query answered for. A
        // package gets in only after the one rule is applied to everything known
        // about it — the union is the *input*, not the result.
        val candidates = HashSet<String>()
        candidates.addAll(markers.iid)
        candidates.addAll(markers.messaging)
        candidates.addAll(markers.receive)
        for (pkg in candidates) {
            if (FcmAppScan.isFcmClient(
                    hasIidService = markers.iid.contains(pkg),
                    hasMessagingEvent = markers.messaging.contains(pkg),
                    hasC2dmSendReceive = markers.c2dmSendReceive.contains(pkg),
                    hasGooglePushReceiver = markers.googleReceive.contains(pkg)
                )
            ) {
                support.fcm.add(pkg)
            }
            if (FcmAppScan.declaresMiPushService(pm, pkg, MIPUSH_SERVICE_CLASS)) {
                support.miPush.add(pkg)
            }
        }
        return support
    }
}
