// Adapted from the locally recovered sample. See THIRD_PARTY_NOTES.md.
package top.canyie.pine;

import android.util.Log;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import top.canyie.pine.callback.MethodHook;
import top.canyie.pine.callback.MethodHook.Unhook;

/* Recovered sample source; see THIRD_PARTY_NOTES.md. */
public final class Pine {
    private static final String TAG = "Pine";
    private static volatile boolean initialized;
    public static final Object[] EMPTY_OBJECT_ARRAY = new Object[0];
    private static final Map<Member, HookRecord> sHookRecords = new ConcurrentHashMap();
    private static final Object sHookLock = new Object();
    private static volatile int hookMode = 2;
    private static HookHandler sHookHandler = new HookHandler() { // from class: top.canyie.pine.Pine.1
        @Override // top.canyie.pine.Pine.HookHandler
        public MethodHook.Unhook handleHook(HookRecord hookRecord, MethodHook methodHook, int i, boolean z, boolean z2) {
            if (methodHook == null) {
                return null;
            }
            hookRecord.addCallback(methodHook);
            return methodHook.new Unhook(hookRecord);
        }

        @Override // top.canyie.pine.Pine.HookHandler
        public void handleUnhook(HookRecord hookRecord, MethodHook methodHook) {
            hookRecord.removeCallback(methodHook);
        }
    };

    public static class CallFrame {
        public Object[] args;
        private final HookRecord hookRecord;
        public final Member method;
        private Object result;
        boolean returnEarly;
        public Object thisObject;
        private Throwable throwable;

        public CallFrame(HookRecord hookRecord, Object obj, Object[] objArr) {
            this.hookRecord = hookRecord;
            this.method = hookRecord.target;
            this.thisObject = obj;
            this.args = objArr;
        }

        public Object getResult() {
            return this.result;
        }

        public Object getResultOrThrowable() throws Throwable {
            Throwable th = this.throwable;
            if (th == null) {
                return this.result;
            }
            throw th;
        }

        public Throwable getThrowable() {
            return this.throwable;
        }

        public boolean hasThrowable() {
            return this.throwable != null;
        }

        public Object invokeOriginalMethod() throws IllegalAccessException, InvocationTargetException {
            return Pine.callBackupMethod(this.hookRecord, this.thisObject, this.args);
        }

        public void resetResult() {
            this.result = null;
            this.throwable = null;
            this.returnEarly = false;
        }

        public void setResult(Object obj) {
            this.result = obj;
            this.throwable = null;
            this.returnEarly = true;
        }

        public void setResultIfNoException(Object obj) {
            if (this.throwable == null) {
                this.result = obj;
                this.returnEarly = true;
            }
        }

        public void setThrowable(Throwable th) {
            this.throwable = th;
            this.result = null;
            this.returnEarly = true;
        }

        public Object invokeOriginalMethod(Object obj, Object... objArr) throws IllegalAccessException, InvocationTargetException {
            return Pine.callBackupMethod(this.hookRecord, obj, objArr);
        }
    }

    public interface HookHandler {
        MethodHook.Unhook handleHook(HookRecord hookRecord, MethodHook methodHook, int i, boolean z, boolean z2);

        void handleUnhook(HookRecord hookRecord, MethodHook methodHook);
    }

    public interface HookMode {
        public static final int AUTO = 0;

        @Deprecated
        public static final int INLINE = 1;
        public static final int INLINE_WITHOUT_JIT = 3;
        public static final int REPLACEMENT = 2;
    }

    public static final class HookRecord {
        public volatile Method backup;
        private final Set<MethodHook> callbacks = new HashSet();
        PineHooker hooker;
        public boolean isStatic;
        public final Member target;

        public HookRecord(Member member) {
            this.target = member;
        }

        public synchronized void addCallback(MethodHook methodHook) {
            this.callbacks.add(methodHook);
        }

        public Object callBackup(Object obj, Object... objArr) throws IllegalAccessException, InvocationTargetException {
            return Pine.callBackupMethod(this, obj, objArr);
        }

        public synchronized boolean emptyCallbacks() {
            return this.callbacks.isEmpty();
        }

        public synchronized MethodHook[] getCallbacks() {
            return (MethodHook[]) this.callbacks.toArray(new MethodHook[0]);
        }

        public boolean isPending() {
            return this.backup == null;
        }

        public synchronized void removeCallback(MethodHook methodHook) {
            this.callbacks.remove(methodHook);
        }
    }

    public interface LibLoader {
        void loadLib();
    }

    private Pine() {
        throw new RuntimeException("Use static methods");
    }

    public static Object callBackupMethod(HookRecord hookRecord, Object obj, Object[] objArr) throws IllegalAccessException, InvocationTargetException {
        Method method = hookRecord.backup;
        if (method == null) {
            int i = 0;
            while (true) {
                Method method2 = hookRecord.backup;
                if (method2 != null) {
                    method = method2;
                    break;
                }
                i++;
                if (i > 1000000) {
                    throw new IllegalStateException("backup not ready for " + hookRecord.target);
                }
                Thread.yield();
            }
        }
        return method.invoke(obj, objArr);
    }

    public static boolean decompile(Member member, boolean z) {
        return false;
    }

    private static void disableHiddenApiPolicy() {
        if (PineConfig.sdkLevel < 28) {
            return;
        }
        try {
            Method declaredMethod = Class.class.getDeclaredMethod("forName", String.class);
            Method declaredMethod2 = Class.class.getDeclaredMethod("getDeclaredMethod", String.class, Class[].class);
            Class cls = (Class) declaredMethod.invoke(null, "dalvik.system.VMRuntime");
            ((Method) declaredMethod2.invoke(cls, "setHiddenApiExemptions", new Class[]{String[].class})).invoke(((Method) declaredMethod2.invoke(cls, "getRuntime", null)).invoke(null, null), new String[]{"L"});
        } catch (Throwable th) {
            if (PineConfig.debug) {
                Log.d(TAG, "hidden api exemption not applied: " + th);
            }
        }
    }

    public static void ensureInitialized() {
        if (initialized) {
            return;
        }
        synchronized (Pine.class) {
            try {
                if (initialized) {
                    return;
                }
                initialize();
                initialized = true;
            } catch (Throwable th) {
                throw th;
            }
        }
    }

    public static HookHandler getHookHandler() {
        return sHookHandler;
    }

    public static int getHookMode() {
        return hookMode;
    }

    public static Object handleCall(HookRecord hookRecord, Object obj, Object[] objArr) throws Throwable {
        if (PineConfig.disableHooks || hookRecord.emptyCallbacks()) {
            try {
                return callBackupMethod(hookRecord, obj, objArr);
            } catch (InvocationTargetException e) {
                throw e.getTargetException();
            }
        }
        CallFrame callFrame = new CallFrame(hookRecord, obj, objArr);
        MethodHook[] callbacks = hookRecord.getCallbacks();
        if (callbacks.length == 0) {
            try {
                return callBackupMethod(hookRecord, obj, objArr);
            } catch (InvocationTargetException e2) {
                throw e2.getTargetException();
            }
        }
        int i = 0;
        while (true) {
            MethodHook methodHook = callbacks[i];
            try {
                methodHook.beforeCall(callFrame);
            } catch (Throwable th) {
                Log.e(TAG, "Unexpected exception occurred when calling " + methodHook.getClass().getName() + ".beforeCall()", th);
                callFrame.resetResult();
            }
            if (callFrame.returnEarly) {
                i++;
                break;
            }
            i++;
            if (i >= callbacks.length) {
                break;
            }
        }
        if (!callFrame.returnEarly) {
            try {
                callFrame.setResult(callFrame.invokeOriginalMethod());
            } catch (InvocationTargetException e3) {
                callFrame.setThrowable(e3.getTargetException());
            }
        }
        int i2 = i - 1;
        do {
            MethodHook methodHook2 = callbacks[i2];
            Object result = callFrame.getResult();
            Throwable throwable = callFrame.getThrowable();
            try {
                methodHook2.afterCall(callFrame);
            } catch (Throwable th2) {
                Log.e(TAG, "Unexpected exception occurred when calling " + methodHook2.getClass().getName() + ".afterCall()", th2);
                if (throwable == null) {
                    callFrame.setResult(result);
                } else {
                    callFrame.setThrowable(throwable);
                }
            }
            i2--;
        } while (i2 >= 0);
        if (callFrame.hasThrowable()) {
            throw callFrame.getThrowable();
        }
        return callFrame.getResult();
    }

    public static MethodHook.Unhook hook(Member member, MethodHook methodHook) {
        return hook(member, methodHook, true);
    }

    private static void initialize() {
        String property = System.getProperty("java.vm.version");
        if (property == null || !property.startsWith("2")) {
            throw new RuntimeException("Only supports ART runtime");
        }
        if (PineConfig.disableHiddenApiPolicy || PineConfig.disableHiddenApiPolicyForPlatformDomain) {
            disableHiddenApiPolicy();
        }
        if (!PineNative.init()) {
            throw new RuntimeException("lsplant::Init failed");
        }
    }

    private static void installLSPlantHook(HookRecord hookRecord) throws SecurityException {
        PineHooker pineHooker = new PineHooker(hookRecord);
        try {
            Method methodDoHook = pineHooker.doHook(hookRecord.target, PineHooker.class.getDeclaredMethod("callback", Object[].class));
            if (methodDoHook != null) {
                hookRecord.hooker = pineHooker;
                hookRecord.backup = methodDoHook;
            } else {
                throw new RuntimeException("LSPlant failed to hook " + hookRecord.target);
            }
        } catch (NoSuchMethodException e) {
            throw new RuntimeException("PineHooker.callback missing (R8 stripped?)", e);
        }
    }

    public static Object invokeOriginalMethod(Member member, Object obj, Object... objArr) throws IllegalAccessException, SecurityException, InvocationTargetException {
        if (member == null) {
            throw new NullPointerException("method == null");
        }
        HookRecord hookRecord = sHookRecords.get(member);
        if (hookRecord != null) {
            return callBackupMethod(hookRecord, obj, objArr);
        }
        if (member instanceof Method) {
            Method method = (Method) member;
            method.setAccessible(true);
            return method.invoke(obj, objArr);
        }
        if (!(member instanceof Constructor)) {
            throw new IllegalArgumentException("method must be of type Method or Constructor");
        }
        ((Constructor) member).setAccessible(true);
        if (obj != null) {
            throw new IllegalArgumentException("Cannot invoke a not hooked Constructor with a non-null receiver");
        }
        try {
            return ((Constructor) member).newInstance(objArr);
        } catch (InstantiationException e) {
            throw new IllegalArgumentException("invalid Constructor", e);
        }
    }

    public static boolean isInitialized() {
        return initialized;
    }

    public static void setHookHandler(HookHandler hookHandler) {
        if (hookHandler == null) {
            throw new NullPointerException("handler == null");
        }
        sHookHandler = hookHandler;
    }

    public static void setHookMode(int i) {
        if (i < 0 || i > 3) {
            throw new IllegalArgumentException("Illegal hookMode " + i);
        }
        if (i == 0) {
            i = 2;
        }
        hookMode = i;
    }

    public static MethodHook.Unhook hook(Member member, MethodHook methodHook, boolean z) throws SecurityException {
        HookRecord hookRecord;
        boolean z2;
        if (PineConfig.debug) {
            Log.d(TAG, "Hooking method " + member + " with callback " + methodHook);
        }
        if (member == null) {
            throw new NullPointerException("method == null");
        }
        if (methodHook == null) {
            throw new NullPointerException("callback == null");
        }
        int modifiers = member.getModifiers();
        if (member instanceof Method) {
            if (Modifier.isAbstract(modifiers)) {
                throw new IllegalArgumentException("Cannot hook abstract methods: " + member);
            }
            ((Method) member).setAccessible(true);
        } else {
            if (!(member instanceof Constructor)) {
                throw new IllegalArgumentException("Only methods and constructors can be hooked: " + member);
            }
            if (Modifier.isStatic(modifiers)) {
                throw new IllegalArgumentException("Cannot hook class initializer: " + member);
            }
            ((Constructor) member).setAccessible(true);
        }
        ensureInitialized();
        synchronized (sHookLock) {
            try {
                Map<Member, HookRecord> map = sHookRecords;
                hookRecord = map.get(member);
                if (hookRecord == null) {
                    hookRecord = new HookRecord(member);
                    hookRecord.isStatic = Modifier.isStatic(modifiers);
                    installLSPlantHook(hookRecord);
                    map.put(member, hookRecord);
                    z2 = true;
                } else {
                    z2 = false;
                }
            } catch (Throwable th) {
                throw th;
            }
        }
        return sHookHandler.handleHook(hookRecord, methodHook, modifiers, z2, z);
    }
}
