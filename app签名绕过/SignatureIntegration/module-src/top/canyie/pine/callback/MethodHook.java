// Adapted from the locally recovered sample. See THIRD_PARTY_NOTES.md.
package top.canyie.pine.callback;

import java.lang.reflect.Member;
import top.canyie.pine.Pine;

/* Recovered sample source; see THIRD_PARTY_NOTES.md. */
public abstract class MethodHook {

    public class Unhook {
        private final Pine.HookRecord hookRecord;

        public Unhook(Pine.HookRecord hookRecord) {
            this.hookRecord = hookRecord;
        }

        public MethodHook getCallback() {
            return MethodHook.this;
        }

        public Member getTarget() {
            return this.hookRecord.target;
        }

        public void unhook() {
            Pine.getHookHandler().handleUnhook(this.hookRecord, MethodHook.this);
        }
    }

    public void afterCall(Pine.CallFrame callFrame) throws Throwable {
    }

    public void beforeCall(Pine.CallFrame callFrame) throws Throwable {
    }
}
