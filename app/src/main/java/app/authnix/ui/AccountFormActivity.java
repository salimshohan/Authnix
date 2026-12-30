package app.authnix.ui;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;

import app.authnix.R;
import app.authnix.model.AccountGroup;
import app.authnix.model.OtpAccount;
import app.authnix.model.OtpAlgorithm;
import app.authnix.model.OtpType;
import app.authnix.security.Base32Codec;
import app.authnix.security.HotpGenerator;
import app.authnix.security.TotpGenerator;
import app.authnix.storage.AccountRepository;
import app.authnix.util.IconCatalog;

/**
 * Dual-purpose Activity for BOTH Manual Add and FULL Edit of an OTP account,
 * complete with a live OTP code preview.
 */
public class AccountFormActivity extends BaseSecureActivity {
    public static final String EXTRA_ACCOUNT_ID = "extra_account_id";

    private AccountRepository repository;
    private OtpAccount editingAccount;

    private TextInputEditText etIssuer;
    private TextInputEditText etAccountName;
    private TextInputEditText etSecret;
    private TextInputEditText etPeriod;
    private TextInputEditText etCounter;
    private TextInputLayout tilPeriod;
    private TextInputLayout tilCounter;
    private RadioGroup rgType;
    private Spinner spAlgorithm;
    private Spinner spDigits;
    private Spinner spGroup;
    private Spinner spIcon;
    private TextView tvPreviewCode;
    private TextView tvPreviewMeta;

    private final List<String> groupOptions = new ArrayList<>();
    private final List<String> iconOptions = IconCatalog.getPresets();
    private final Handler previewHandler = new Handler(Looper.getMainLooper());
    private final Runnable previewTicker = new Runnable() {
        @Override
        public void run() {
            updatePreview();
            previewHandler.postDelayed(this, 1000L);
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_account_form);

        repository = AccountRepository.getInstance(this);
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        etIssuer = findViewById(R.id.etIssuer);
        etAccountName = findViewById(R.id.etAccountName);
        etSecret = findViewById(R.id.etSecret);
        etPeriod = findViewById(R.id.etPeriod);
        etCounter = findViewById(R.id.etCounter);
        tilPeriod = findViewById(R.id.tilPeriod);
        tilCounter = findViewById(R.id.tilCounter);
        rgType = findViewById(R.id.rgType);
        spAlgorithm = findViewById(R.id.spAlgorithm);
        spDigits = findViewById(R.id.spDigits);
        spGroup = findViewById(R.id.spGroup);
        spIcon = findViewById(R.id.spIcon);
        tvPreviewCode = findViewById(R.id.tvPreviewCode);
        tvPreviewMeta = findViewById(R.id.tvPreviewMeta);
        MaterialButton btnSave = findViewById(R.id.btnSave);

        setupSpinners();

        String accountId = getIntent().getStringExtra(EXTRA_ACCOUNT_ID);
        if (accountId != null) {
            editingAccount = repository.findById(accountId);
        }

        if (editingAccount != null) {
            toolbar.setTitle(R.string.form_title_edit);
            populateFields(editingAccount);
        } else {
            toolbar.setTitle(R.string.form_title_add);
        }

        rgType.setOnCheckedChangeListener((group, checkedId) -> {
            boolean isHotp = checkedId == R.id.rbHotp;
            tilPeriod.setVisibility(isHotp ? View.GONE : View.VISIBLE);
            tilCounter.setVisibility(isHotp ? View.VISIBLE : View.GONE);
            updatePreview();
        });

        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updatePreview();
            }
            @Override
            public void afterTextChanged(Editable s) {}
        };
        etSecret.addTextChangedListener(watcher);
        etPeriod.addTextChangedListener(watcher);
        etCounter.addTextChangedListener(watcher);

        AdapterView.OnItemSelectedListener itemListener = new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                updatePreview();
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        };
        spAlgorithm.setOnItemSelectedListener(itemListener);
        spDigits.setOnItemSelectedListener(itemListener);

        btnSave.setOnClickListener(v -> saveAccount());
    }

    @Override
    protected void onResume() {
        super.onResume();
        previewHandler.post(previewTicker);
    }

    @Override
    protected void onPause() {
        super.onPause();
        previewHandler.removeCallbacks(previewTicker);
    }

    private void setupSpinners() {
        String[] algorithms = new String[]{"SHA1", "SHA256", "SHA512"};
        spAlgorithm.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, algorithms));

        String[] digits = new String[]{"6", "7", "8"};
        spDigits.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, digits));

        groupOptions.clear();
        groupOptions.add("None");
        for (AccountGroup g : repository.getGroups()) {
            groupOptions.add(g.getName());
        }
        spGroup.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, groupOptions));

        List<String> iconLabels = new ArrayList<>();
        for (String key : iconOptions) {
            iconLabels.add(key.isEmpty() ? "Auto (Monogram)" : key.substring(0, 1).toUpperCase() + key.substring(1));
        }
        spIcon.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, iconLabels));
    }

    private void populateFields(OtpAccount a) {
        etIssuer.setText(a.getIssuer());
        etAccountName.setText(a.getAccountName());
        etSecret.setText(a.getSecretBase32());
        etPeriod.setText(String.valueOf(a.getPeriodSeconds()));
        etCounter.setText(String.valueOf(a.getCounter()));

        if (a.getType() == OtpType.HOTP) {
            rgType.check(R.id.rbHotp);
            tilPeriod.setVisibility(View.GONE);
            tilCounter.setVisibility(View.VISIBLE);
        } else {
            rgType.check(R.id.rbTotp);
            tilPeriod.setVisibility(View.VISIBLE);
            tilCounter.setVisibility(View.GONE);
        }

        spAlgorithm.setSelection(a.getAlgorithm().ordinal());
        spDigits.setSelection(Math.max(0, Math.min(2, a.getDigits() - 6)));

        int groupIdx = 0;
        for (int i = 1; i < groupOptions.size(); i++) {
            if (groupOptions.get(i).equalsIgnoreCase(a.getGroup())) {
                groupIdx = i;
                break;
            }
        }
        spGroup.setSelection(groupIdx);

        int iconIdx = iconOptions.indexOf(a.getIconKey());
        spIcon.setSelection(Math.max(0, iconIdx));
    }

    private void updatePreview() {
        String secret = textOf(etSecret);
        if (!Base32Codec.isValid(secret)) {
            tvPreviewCode.setText("--- ---");
            tvPreviewMeta.setText("Enter a valid Base32 secret key");
            return;
        }
        try {
            OtpAlgorithm alg = OtpAlgorithm.fromString((String) spAlgorithm.getSelectedItem());
            int digits = Integer.parseInt((String) spDigits.getSelectedItem());
            boolean isHotp = rgType.getCheckedRadioButtonId() == R.id.rbHotp;
            if (isHotp) {
                long counter = parseLong(textOf(etCounter), 0L);
                String code = HotpGenerator.generate(secret, counter, digits, alg);
                tvPreviewCode.setText(TotpGenerator.formatCode(code));
                tvPreviewMeta.setText("HOTP • Counter " + counter + " • " + alg.getLabel());
            } else {
                int period = Math.max(10, (int) parseLong(textOf(etPeriod), 30L));
                long nowSec = System.currentTimeMillis() / 1000L;
                String code = TotpGenerator.generate(secret, nowSec, period, digits, alg);
                int rem = TotpGenerator.getRemainingSeconds(nowSec, period);
                tvPreviewCode.setText(TotpGenerator.formatCode(code));
                tvPreviewMeta.setText("TOTP • " + rem + "s remaining • " + alg.getLabel());
            }
        } catch (Exception e) {
            tvPreviewCode.setText("ERROR");
            tvPreviewMeta.setText(e.getMessage());
        }
    }

    private void saveAccount() {
        String issuer = textOf(etIssuer);
        String accountName = textOf(etAccountName);
        String secret = Base32Codec.normalize(textOf(etSecret));

        if (issuer.isEmpty() && accountName.isEmpty()) {
            Toast.makeText(this, "Please enter an issuer or account name.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!Base32Codec.isValid(secret)) {
            Toast.makeText(this, "Please enter a valid Base32 secret key.", Toast.LENGTH_SHORT).show();
            return;
        }

        OtpAccount target = editingAccount != null ? editingAccount : new OtpAccount();
        target.setIssuer(issuer);
        target.setAccountName(accountName);
        target.setSecretBase32(secret);
        target.setType(rgType.getCheckedRadioButtonId() == R.id.rbHotp ? OtpType.HOTP : OtpType.TOTP);
        target.setAlgorithm(OtpAlgorithm.fromString((String) spAlgorithm.getSelectedItem()));
        target.setDigits(Integer.parseInt((String) spDigits.getSelectedItem()));
        target.setPeriodSeconds(Math.max(10, (int) parseLong(textOf(etPeriod), 30L)));
        target.setCounter(Math.max(0L, parseLong(textOf(etCounter), 0L)));

        String selectedGroup = (String) spGroup.getSelectedItem();
        target.setGroup("None".equals(selectedGroup) ? "" : selectedGroup);
        target.setIconKey(iconOptions.get(Math.max(0, spIcon.getSelectedItemPosition())));

        repository.upsertAccount(target);
        Toast.makeText(this, editingAccount != null ? "Account updated" : "Account added", Toast.LENGTH_SHORT).show();
        finish();
    }

    private static String textOf(TextInputEditText et) {
        return et.getText() == null ? "" : et.getText().toString().trim();
    }

    private static long parseLong(String s, long fallback) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
