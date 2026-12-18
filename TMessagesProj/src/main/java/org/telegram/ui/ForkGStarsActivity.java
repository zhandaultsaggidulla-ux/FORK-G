package org.telegram.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;

public class ForkGStarsActivity extends BaseFragment {

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);

        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setTitle("FORK G STARS");
        simpleActionBar.setActionBarMenuOnItemClick(
            new ActionBar.ActionBarMenuOnItemClick() {
                @Override
                public void onItemClick(int id) {
                    if (id == -1) {
                        finishFragment();
                    }
                }
            }
        );

        FrameLayout root = new FrameLayout(context);
        root.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
        fragmentView = root;

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setPadding(
            AndroidUtilities.dp(24),
            AndroidUtilities.dp(48),
            AndroidUtilities.dp(24),
            AndroidUtilities.dp(24)
        );

        TextView title = new TextView(context);
        title.setText("FORK G STARS");
        title.setTextSize(27);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setTextColor(0xFFFFA928);
        title.setGravity(Gravity.CENTER);

        TextView subtitle = new TextView(context);
        subtitle.setText("Твой виртуальный кошелёк");
        subtitle.setTextSize(16);
        subtitle.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, AndroidUtilities.dp(12), 0, AndroidUtilities.dp(32));

        TextView status = new TextView(context);
        status.setText("Подключение к серверу ещё не настроено.");
        status.setTextSize(14);
        status.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
        status.setGravity(Gravity.CENTER);

        TextView info = new TextView(context);
        info.setText(
            "Здесь будут отображаться:\\n\\n" +
            "• Баланс FORK G STARS\\n" +
            "• История операций\\n" +
            "• Полученные подарки\\n" +
            "• Переводы другим пользователям\\n\\n" +
            "Вход будет выполняться через подтверждение Telegram."
        );
        info.setTextSize(15);
        info.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        info.setGravity(Gravity.CENTER);
        info.setPadding(0, AndroidUtilities.dp(28), 0, 0);

        content.addView(title, new LinearLayout.LayoutParams(
            -1, AndroidUtilities.dp(42)
        ));
        content.addView(subtitle, new LinearLayout.LayoutParams(
            -1, -2
        ));
        content.addView(status, new LinearLayout.LayoutParams(
            -1, -2
        ));
        content.addView(info, new LinearLayout.LayoutParams(
            -1, -2
        ));

        root.addView(content, new FrameLayout.LayoutParams(
            -1, -2, Gravity.TOP
        ));

        return fragmentView;
    }
}
