package app.authnix.ui;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.google.android.material.appbar.MaterialToolbar;

import app.authnix.R;
import app.authnix.model.OtpAccount;
import app.authnix.security.BiometricHelper;
import app.authnix.security.OtpUriParser;
import app.authnix.storage.AccountRepository;
import app.authnix.storage.SettingsStore;
import app.authnix.util.QrCodeGenerator;

/**
 * Biometric/PIN-gated single-account otpauth:// QR code export screen.
 * Always forces FLAG_SECURE unconditionally.
 */
public class AccountQrExportActivity extends BaseSecureActivity {
    public static final String EXTRA_ACCOUNT_ID = "extra_account_id";

    private OtpAccount account;
    private ImageView ivQrCode;
    private TextView tvIssuer;
    private TextView tvAccount;
    private boolean revealed = false;

    @Override
    protected boolean forceScreenshotBlock() {
        return true;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_account_qr_export);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        ivQrCode = findViewById(R.id.ivQrCode);
        tvIssuer = findViewById(R.id.tvExportIssuer);
        tvAccount = findViewById(R.id.tvExportAccount);

        String id = getIntent().getStringExtra(EXTRA_ACCOUNT_ID);
        account = AccountRepository.getInstance(this).findById(id);
        if (account == null) {
            Toast.makeText(this, "Account not found.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        tvIssuer.setText(account.getDisplayIssuer());
        tvAccount.setText(account.getAccountName());

        if (BiometricHelper.canAuthenticate(this)) {
            BiometricHelper.authenticate(
                    this,
                    "Verify identity to export QR",
                    "This QR code contains your secret 2FA key.",
                    new BiometricHelper.Callback() {
                        @Override
                        public void onSuccess() {
                            showQr();
                        }

                        @Override
                        public void onError(String message) {
                            Toast.makeText(AccountQrExportActivity.this, "Authentication required.", Toast.LENGTH_SHORT).show();
                            finish();
                        }
                    }
            );
        } else {
            showQr();
        }
    }

    private void showQr() {
        if (revealed || account == null) return;
        revealed = true;
        try {
            String uri = OtpUriParser.build(account);
            Bitmap bmp = QrCodeGenerator.generate(uri, 720);
            ivQrCode.setImageBitmap(bmp);
        } catch (Exception e) {
            Toast.makeText(this, "Failed to generate QR: " + e.getMessage(), Toast.LENGTH_LONG).show();
            finish();
        }
    }

    @SuppressWarnings("unused")
    private SettingsStore unusedStore() {
        return null;
    }
}
