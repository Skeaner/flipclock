# Keep AndroidManifest-declared components and custom views
-keep public class io.github.skeaner.flipclock.tv.FlipClockDreamService
-keep public class io.github.skeaner.flipclock.tv.FlipClockAccessibilityService
-keep public class io.github.skeaner.flipclock.tv.FlipClockRevivalListener
-keep public class io.github.skeaner.flipclock.tv.RevivalSyncService
-keep public class io.github.skeaner.flipclock.tv.RevivalAccountService
-keep public class io.github.skeaner.flipclock.tv.BootCompletedReceiver
-keep public class io.github.skeaner.flipclock.tv.MainSettingsActivity
-keep public class io.github.skeaner.flipclock.tv.PreviewActivity
-keep public class io.github.skeaner.flipclock.tv.core.FlipClockView {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
}
