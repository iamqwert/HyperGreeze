package io.github.iamqwert.hypergreeze

import android.content.Intent
import android.content.pm.ResolveInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GreezeBroadcastGateTest {

    private val gmsUid = 10135
    private val calleeUid = 10136
    private val isGms: (Int) -> Boolean = { it == gmsUid }

    private class FakeIntent(
        private val actionName: String?,
        private val pkgName: String?,
        private val flagsValue: Int = 0
    ) : Intent() {
        override fun getAction(): String? = actionName
        override fun getPackage(): String? = pkgName
        override fun getFlags(): Int = flagsValue
    }

    // ---------- S9: BroadcastQueueModernStubImpl#checkApplicationAutoStart ----------

    class FakeBroadcastQueue
    class FakeBroadcastRecord {
        @JvmField var callerPackage: String? = null
        @JvmField var callingUid: Int = 0
        @JvmField var intent: Intent? = null
    }
    class FakeBroadcastQueueModernStubImpl {
        fun checkApplicationAutoStart(
            queue: FakeBroadcastQueue,
            record: FakeBroadcastRecord,
            resolve: ResolveInfo?
        ): Boolean = false
    }

    @Test
    fun s9AllowsOnlyGmsC2dmTargetsAndProceedsOtherwise() {
        val fw = FakeXposedFramework()
        val loader = MapClassLoader(
            mapOf(
                "com.android.server.am.BroadcastQueueModernStubImpl" to FakeBroadcastQueueModernStubImpl::class.java,
                "com.android.server.am.BroadcastQueue" to FakeBroadcastQueue::class.java,
                "com.android.server.am.BroadcastRecord" to FakeBroadcastRecord::class.java
            )
        )
        GreezeHooks.hookBroadcastQueueModernStubImpl(fw.env(loader, gmsUid = gmsUid, isGmsUid = isGms))

        val method = FakeBroadcastQueueModernStubImpl::class.java.getDeclaredMethod(
            "checkApplicationAutoStart",
            FakeBroadcastQueue::class.java,
            FakeBroadcastRecord::class.java,
            ResolveInfo::class.java
        )
        val hook = fw.hookFor(
            FakeBroadcastQueueModernStubImpl::class.java,
            "checkApplicationAutoStart",
            FakeBroadcastQueue::class.java,
            FakeBroadcastRecord::class.java,
            ResolveInfo::class.java
        )
        val stub = FakeBroadcastQueueModernStubImpl()

        val gmsRecord = FakeBroadcastRecord().apply {
            callerPackage = HookerSupport.GMS_PACKAGE_NAME
            callingUid = gmsUid
            intent = FakeIntent(
                HookerSupport.ACTION_REMOTE_INTENT,
                HookerSupport.GMS_PACKAGE_NAME
            )
        }
        val gmsChain = FakeChain(
            method, stub, false, FakeBroadcastQueue(), gmsRecord, null
        )
        assertEquals(true, hook.intercept(gmsChain))
        assertEquals(0, gmsChain.proceedCount)

        val otherRecord = FakeBroadcastRecord().apply {
            callerPackage = "com.example.other"
            callingUid = 10200
            intent = FakeIntent(
                HookerSupport.ACTION_REMOTE_INTENT,
                HookerSupport.GMS_PACKAGE_NAME
            )
        }
        val otherChain = FakeChain(
            method, stub, false, FakeBroadcastQueue(), otherRecord, null
        )
        assertEquals(false, hook.intercept(otherChain))
        assertEquals(1, otherChain.proceedCount)

        val otherActionRecord = FakeBroadcastRecord().apply {
            callerPackage = HookerSupport.GMS_PACKAGE_NAME
            callingUid = gmsUid
            intent = FakeIntent("com.example.OTHER_ACTION", HookerSupport.GMS_PACKAGE_NAME)
        }
        val otherActionChain = FakeChain(
            method, stub, false, FakeBroadcastQueue(), otherActionRecord, null
        )
        assertEquals(false, hook.intercept(otherActionChain))
        assertEquals(1, otherActionChain.proceedCount)
    }

    // ---------- S10: GreezeManagerService#isRestrictReceiver ----------

    class FakeGreezeManagerService {
        val frozenUids = mutableSetOf<Int>()
        var thawCalls = 0
        var lastThawUid = -1

        fun isRestrictReceiver(
            intent: Intent,
            callerUid: Int,
            callerPkg: String?,
            calleeUid: Int,
            calleePkg: String?
        ): Boolean = true

        fun thawUidAsync(uid: Int, delay: Int, reason: String?) {
            thawCalls++
            lastThawUid = uid
        }

        fun isUidFrozen(uid: Int): Boolean = frozenUids.contains(uid)
    }

    @Test
    fun s10AllowsGmsC2dmAndThawsOnlyFrozenCallee() {
        val fw = FakeXposedFramework()
        val loader = MapClassLoader(
            mapOf(
                "com.miui.server.greeze.GreezeManagerService" to FakeGreezeManagerService::class.java
            )
        )
        GreezeHooks.hookIsRestrictReceiver(fw.env(loader, gmsUid = gmsUid, isGmsUid = isGms))

        val method = FakeGreezeManagerService::class.java.getDeclaredMethod(
            "isRestrictReceiver",
            Intent::class.java,
            Int::class.javaPrimitiveType!!,
            String::class.java,
            Int::class.javaPrimitiveType!!,
            String::class.java
        )
        val hook = fw.hookFor(
            FakeGreezeManagerService::class.java,
            "isRestrictReceiver",
            Intent::class.java,
            Int::class.javaPrimitiveType!!,
            String::class.java,
            Int::class.javaPrimitiveType!!,
            String::class.java
        )
        val service = FakeGreezeManagerService()
        val intent = FakeIntent(HookerSupport.ACTION_REMOTE_INTENT, null)

        val notFrozenChain = FakeChain(
            method, service, true,
            intent, gmsUid, HookerSupport.GMS_PACKAGE_NAME,
            calleeUid, HookerSupport.GMS_PACKAGE_NAME
        )
        assertEquals(false, hook.intercept(notFrozenChain))
        assertEquals(0, notFrozenChain.proceedCount)
        assertEquals(0, service.thawCalls)

        service.frozenUids.add(calleeUid)
        val frozenChain = FakeChain(
            method, service, true,
            intent, gmsUid, HookerSupport.GMS_PACKAGE_NAME,
            calleeUid, HookerSupport.GMS_PACKAGE_NAME
        )
        assertEquals(false, hook.intercept(frozenChain))
        assertEquals(0, frozenChain.proceedCount)
        assertEquals(1, service.thawCalls)
        assertEquals(calleeUid, service.lastThawUid)

        val otherActionChain = FakeChain(
            method, service, true,
            FakeIntent("com.example.OTHER", null), gmsUid, HookerSupport.GMS_PACKAGE_NAME,
            calleeUid, HookerSupport.GMS_PACKAGE_NAME
        )
        assertEquals(true, hook.intercept(otherActionChain))
        assertEquals(1, otherActionChain.proceedCount)

        val otherCallerChain = FakeChain(
            method, service, true,
            intent, 10200, "com.example.other",
            calleeUid, HookerSupport.GMS_PACKAGE_NAME
        )
        assertEquals(true, hook.intercept(otherCallerChain))
        assertEquals(1, otherCallerChain.proceedCount)
    }
}
