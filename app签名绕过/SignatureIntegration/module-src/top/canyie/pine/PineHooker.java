// Adapted from the locally recovered sample. See THIRD_PARTY_NOTES.md.
package top.canyie.pine;

import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.util.Arrays;
import top.canyie.pine.Pine;

/* Recovered sample source; see THIRD_PARTY_NOTES.md. */
public final class PineHooker {
    final Pine.HookRecord hookRecord;

    public PineHooker(Pine.HookRecord hookRecord) {
        this.hookRecord = hookRecord;
    }

    public Object callback(Object[] objArr) throws Throwable {
        Object obj;
        if (this.hookRecord.isStatic) {
            obj = null;
        } else {
            obj = objArr[0];
            objArr = Arrays.copyOfRange(objArr, 1, objArr.length);
        }
        return Pine.handleCall(this.hookRecord, obj, objArr);
    }

    public native Method doHook(Member member, Method method);

    public native boolean doUnhook(Member member);
}
