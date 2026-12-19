package org.telegram.ui;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public class ForkGStarsActivity extends BaseFragment {

    private static final String API = "http://127.0.0.1:3088";
    private static final String KEY_ALIAS = "ForkGStarsSessionKey";
    private static final String PREFS = "forkg_stars_secure";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService worker =
            Executors.newSingleThreadExecutor();

    private TextView statusText;
    private TextView balanceText;
    private TextView transactionsText;
    private TextView connectButton;
    private TextView refreshButton;
    private TextView logoutButton;

    private String pollToken;
    private long pollStartedAt;
    private boolean destroyed;
    private boolean waitingForAuth;

    private final Runnable pollRunnable = this::pollAuthorization;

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

        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setPadding(
                AndroidUtilities.dp(24),
                AndroidUtilities.dp(35),
                AndroidUtilities.dp(24),
                AndroidUtilities.dp(30)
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
        subtitle.setTextColor(
                Theme.getColor(Theme.key_windowBackgroundWhiteBlackText)
        );
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, AndroidUtilities.dp(10), 0,
                AndroidUtilities.dp(30));

        balanceText = new TextView(context);
        balanceText.setText("Баланс: —");
        balanceText.setTextSize(25);
        balanceText.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        balanceText.setTextColor(0xFFFFA928);
        balanceText.setGravity(Gravity.CENTER);
        balanceText.setPadding(0, AndroidUtilities.dp(12), 0,
                AndroidUtilities.dp(20));

        statusText = new TextView(context);
        statusText.setText("Проверка подключения...");
        statusText.setTextSize(14);
        statusText.setGravity(Gravity.CENTER);
        statusText.setTextColor(
                Theme.getColor(Theme.key_windowBackgroundWhiteGrayText)
        );

        connectButton = makeButton(context, "Подключить Telegram");
        refreshButton = makeButton(context, "Обновить баланс");
        logoutButton = makeButton(context, "Выйти из кошелька");

        transactionsText = new TextView(context);
        transactionsText.setText("История операций появится после входа.");
        transactionsText.setTextSize(14);
        transactionsText.setTextColor(
                Theme.getColor(Theme.key_windowBackgroundWhiteBlackText)
        );
        transactionsText.setPadding(0, AndroidUtilities.dp(28), 0, 0);

        connectButton.setOnClickListener(v -> startAuthorization());
        refreshButton.setOnClickListener(v -> loadWallet());
        logoutButton.setOnClickListener(v -> logout());

        content.addView(title, new LinearLayout.LayoutParams(
                -1, AndroidUtilities.dp(42)));
        content.addView(subtitle, new LinearLayout.LayoutParams(-1, -2));
        content.addView(balanceText, new LinearLayout.LayoutParams(-1, -2));
        content.addView(statusText, new LinearLayout.LayoutParams(-1, -2));

        content.addView(connectButton, buttonParams());
        content.addView(refreshButton, buttonParams());
        content.addView(logoutButton, buttonParams());

        content.addView(transactionsText, new LinearLayout.LayoutParams(
                -1, -2));

        scroll.addView(content);

        FrameLayout root = new FrameLayout(context);
        root.setBackgroundColor(
                Theme.getColor(Theme.key_windowBackgroundWhite)
        );
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        fragmentView = root;

        loadWallet();
        return fragmentView;
    }

    private TextView makeButton(Context context, String text) {
        TextView button = new TextView(context);
        button.setText(text);
        button.setTextSize(14);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setGravity(Gravity.CENTER);
        button.setTextColor(
                Theme.getColor(Theme.key_featuredStickers_buttonText)
        );
        button.setBackground(
                Theme.createSimpleSelectorRoundRectDrawable(
                        AndroidUtilities.dp(8),
                        Theme.getColor(Theme.key_featuredStickers_addButton),
                        Theme.getColor(Theme.key_featuredStickers_addButtonPressed)
                )
        );
        button.setPadding(
                AndroidUtilities.dp(16), 0,
                AndroidUtilities.dp(16), 0
        );
        return button;
    }

    private LinearLayout.LayoutParams buttonParams() {
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-1, AndroidUtilities.dp(46));
        params.topMargin = AndroidUtilities.dp(12);
        return params;
    }

    private void setStatus(String text) {
        if (!destroyed && statusText != null) {
            statusText.setText(text);
        }
    }

    private void startAuthorization() {
        if (waitingForAuth || destroyed) {
            return;
        }

        waitingForAuth = true;
        connectButton.setEnabled(false);
        setStatus("Создаём ссылку для входа...");

        worker.execute(() -> {
            try {
                JSONObject result = request(
                        "POST", "/api/auth/link", new JSONObject(), null
                );

                String token = result.getString("pollToken");
                String telegramUrl = result.getString("telegramUrl");

                pollToken = token;
                pollStartedAt = SystemClock.elapsedRealtime();

                handler.post(() -> {
                    if (destroyed) return;

                    try {
                        Intent intent = new Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse(telegramUrl)
                        );
                        getParentActivity().startActivity(intent);
                        setStatus("Подтверди вход через Telegram-бота. Ожидаем подтверждение...");
                        handler.postDelayed(pollRunnable, 3000);
                    } catch (Exception e) {
                        waitingForAuth = false;
                        connectButton.setEnabled(true);
                        setStatus("Не удалось открыть Telegram.");
                    }
                });
            } catch (Exception e) {
                showError("Не удалось создать ссылку: " + errorText(e));
            }
        });
    }

    private void pollAuthorization() {
        if (destroyed || !waitingForAuth || pollToken == null) {
            return;
        }

        if (SystemClock.elapsedRealtime() - pollStartedAt > 600000) {
            waitingForAuth = false;
            pollToken = null;
            connectButton.setEnabled(true);
            setStatus("Время ожидания истекло. Попробуй подключиться снова.");
            return;
        }

        worker.execute(() -> {
            try {
                JSONObject result = request(
                        "GET", "/api/auth/status", null, pollToken
                );

                String state = result.optString("status", "unknown");

                if ("pending".equals(state)) {
                    handler.post(() -> {
                        if (!destroyed && waitingForAuth) {
                            setStatus("Ожидаем подтверждение в Telegram...");
                            handler.postDelayed(pollRunnable, 3000);
                        }
                    });
                } else if ("confirmed".equals(state)) {
                    completeAuthorization();
                } else {
                    handler.post(() -> {
                        waitingForAuth = false;
                        pollToken = null;
                        connectButton.setEnabled(true);
                        setStatus("Авторизация: " + state +
                                ". Попробуй подключиться снова.");
                    });
                }
            } catch (Exception e) {
                handler.post(() -> {
                    if (!destroyed && waitingForAuth) {
                        setStatus("Нет ответа сервера. Повторяем проверку...");
                        handler.postDelayed(pollRunnable, 5000);
                    }
                });
            }
        });
    }

    private void completeAuthorization() {
        try {
            JSONObject result = request(
                    "POST", "/api/auth/complete", new JSONObject(), pollToken
            );

            String sessionToken = result.getString("sessionToken");

            // Не сохраняем токен, если шифрование не сработало.
            saveSession(sessionToken);

            pollToken = null;
            waitingForAuth = false;

            handler.post(() -> {
                if (!destroyed) {
                    setStatus("Telegram успешно подключён.");
                    connectButton.setEnabled(true);
                    loadWallet();
                }
            });
        } catch (Exception e) {
            showError("Не удалось завершить вход: " + errorText(e));
        }
    }

    private void loadWallet() {
        if (destroyed) return;

        final String token;
        try {
            token = readSession();
        } catch (Exception e) {
            setStatus("Не удалось расшифровать сессию. Войди заново.");
            return;
        }

        if (token == null || token.isEmpty()) {
            balanceText.setText("Баланс: —");
            transactionsText.setText("История операций появится после входа.");
            setStatus("Подключи Telegram, чтобы открыть кошелёк.");
            connectButton.setEnabled(true);
            return;
        }

        setStatus("Загружаем кошелёк...");

        worker.execute(() -> {
            try {
                JSONObject wallet = request(
                        "GET", "/api/wallet/me", null, token
                );

                String balance = wallet.optString("balance", "0");

                JSONArray transactions = null;
                try {
                    JSONObject history = request(
                            "GET", "/api/wallet/transactions?limit=10&offset=0",
                            null, token
                    );
                    transactions = history.optJSONArray("transactions");
                } catch (Exception ignored) {
                }

                final String historyText = formatTransactions(transactions);

                handler.post(() -> {
                    if (destroyed) return;
                    balanceText.setText("Баланс: " + balance + " STARS");
                    transactionsText.setText(historyText);
                    setStatus("Кошелёк подключён.");
                    connectButton.setEnabled(true);
                });
            } catch (Exception e) {
                showError("Ошибка загрузки кошелька: " + errorText(e));
            }
        });
    }

    private String formatTransactions(JSONArray transactions) {
        if (transactions == null || transactions.length() == 0) {
            return "История операций пока пуста.";
        }

        StringBuilder text = new StringBuilder("Последние операции\n\n");

        for (int i = 0; i < transactions.length(); i++) {
            JSONObject item = transactions.optJSONObject(i);
            if (item == null) continue;

            String amount = item.optString("amount", "0");
            String type = item.optString("type", "Операция");
            String description = item.optString("description", "");

            text.append("• ")
                    .append(type)
                    .append(": ")
                    .append(amount)
                    .append(" STARS");

            if (!description.isEmpty()) {
                text.append("\n  ").append(description);
            }

            text.append("\n\n");
        }

        return text.toString();
    }

    private void logout() {
        handler.removeCallbacks(pollRunnable);
        waitingForAuth = false;
        pollToken = null;

        try {
            clearSession();
            balanceText.setText("Баланс: —");
            transactionsText.setText("История операций появится после входа.");
            setStatus("Сессия завершена. Можно подключить другой аккаунт.");
            connectButton.setEnabled(true);
        } catch (Exception e) {
            setStatus("Не удалось очистить сессию.");
        }
    }

    private JSONObject request(
            String method,
            String path,
            JSONObject body,
            String bearer
    ) throws Exception {
        HttpURLConnection connection = null;

        try {
            URL url = new URL(API + path);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod(method);
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(15000);
            connection.setUseCaches(false);
            connection.setRequestProperty("Accept", "application/json");

            if (bearer != null) {
                connection.setRequestProperty(
                        "Authorization", "Bearer " + bearer
                );
            }

            if (body != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty(
                        "Content-Type", "application/json; charset=UTF-8"
                );

                byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(bytes);
                }
            }

            int code = connection.getResponseCode();
            InputStream stream = code >= 200 && code < 300
                    ? connection.getInputStream()
                    : connection.getErrorStream();

            StringBuilder response = new StringBuilder();

            if (stream != null) {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        response.append(line);
                    }
                }
            }

            if (code < 200 || code >= 300) {
                throw new Exception("HTTP " + code + ": " + response);
            }

            return new JSONObject(response.toString());
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private SharedPreferences preferences() {
        return getParentActivity().getSharedPreferences(
                PREFS, Context.MODE_PRIVATE
        );
    }

    private SecretKey getSecretKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);

        if (!keyStore.containsAlias(KEY_ALIAS)) {
            KeyGenerator generator = KeyGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore"
            );

            generator.init(new KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT |
                            KeyProperties.PURPOSE_DECRYPT
            )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(
                            KeyProperties.ENCRYPTION_PADDING_NONE
                    )
                    .setRandomizedEncryptionRequired(true)
                    .setUserAuthenticationRequired(false)
                    .build());

            generator.generateKey();
        }

        return (SecretKey) keyStore.getKey(KEY_ALIAS, null);
    }

    private void saveSession(String token) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getSecretKey());

        byte[] encrypted = cipher.doFinal(
                token.getBytes(StandardCharsets.UTF_8)
        );

        boolean saved = preferences().edit()
                .putString("session_iv",
                        Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP))
                .putString("session_data",
                        Base64.encodeToString(encrypted, Base64.NO_WRAP))
                .commit();

        if (!saved) {
            throw new Exception("Не удалось сохранить зашифрованную сессию");
        }
    }

    private String readSession() throws Exception {
        SharedPreferences prefs = preferences();

        String ivText = prefs.getString("session_iv", null);
        String dataText = prefs.getString("session_data", null);

        if (ivText == null || dataText == null) {
            return null;
        }

        byte[] iv = Base64.decode(ivText, Base64.NO_WRAP);
        byte[] encrypted = Base64.decode(dataText, Base64.NO_WRAP);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(
                Cipher.DECRYPT_MODE,
                getSecretKey(),
                new GCMParameterSpec(128, iv)
        );

        return new String(
                cipher.doFinal(encrypted), StandardCharsets.UTF_8
        );
    }

    private void clearSession() {
        preferences().edit().clear().commit();

        try {
            KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
            keyStore.load(null);
            if (keyStore.containsAlias(KEY_ALIAS)) {
                keyStore.deleteEntry(KEY_ALIAS);
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private String errorText(Exception e) {
        String message = e.getMessage();
        return message == null ? "неизвестная ошибка" : message;
    }

    private void showError(String message) {
        handler.post(() -> {
            if (destroyed) return;
            setStatus(message);
            if (connectButton != null) {
                connectButton.setEnabled(true);
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();

        if (fragmentView != null && !destroyed) {
            loadWallet();
        }
    }

    @Override
    public void onFragmentDestroy() {
        destroyed = true;
        waitingForAuth = false;
        pollToken = null;
        handler.removeCallbacks(pollRunnable);
        worker.shutdownNow();
        super.onFragmentDestroy();
    }
}
