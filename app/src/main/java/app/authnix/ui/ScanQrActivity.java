package app.authnix.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ExperimentalGetImage;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.barcode.BarcodeScanner;
import com.google.mlkit.vision.barcode.BarcodeScannerOptions;
import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

import app.authnix.R;
import app.authnix.model.OtpAccount;
import app.authnix.security.OtpUriParser;
import app.authnix.storage.AccountRepository;

/**
 * CameraX + ML Kit on-device QR scanner with Gallery image picker support.
 * Handles both single otpauth:// URIs and Google Authenticator otpauth-migration:// payloads.
 */
public class ScanQrActivity extends BaseSecureActivity {
    private PreviewView previewView;
    private BarcodeScanner barcodeScanner;
    private ExecutorService cameraExecutor;
    private final AtomicBoolean handled = new AtomicBoolean(false);

    private ActivityResultLauncher<String> cameraPermissionLauncher;
    private ActivityResultLauncher<String> galleryPickerLauncher;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scan_qr);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        previewView = findViewById(R.id.previewView);
        MaterialButton btnPickGallery = findViewById(R.id.btnPickGallery);
        MaterialButton btnManualEntry = findViewById(R.id.btnManualEntry);

        BarcodeScannerOptions options = new BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build();
        barcodeScanner = BarcodeScanning.getClient(options);
        cameraExecutor = Executors.newSingleThreadExecutor();

        cameraPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted) {
                        startCamera();
                    } else {
                        Toast.makeText(this, "Camera permission denied. You can scan from gallery or enter manually.", Toast.LENGTH_LONG).show();
                    }
                }
        );

        galleryPickerLauncher = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                this::scanFromGalleryUri
        );

        btnPickGallery.setOnClickListener(v -> galleryPickerLauncher.launch("image/*"));
        btnManualEntry.setOnClickListener(v -> {
            startActivity(new Intent(this, AccountFormActivity.class));
            finish();
        });

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = future.get();
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                ImageAnalysis analysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build();
                analysis.setAnalyzer(cameraExecutor, this::analyzeImageProxy);

                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis);
            } catch (Exception e) {
                Toast.makeText(this, "Failed to start camera: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    @OptIn(markerClass = ExperimentalGetImage.class)
    private void analyzeImageProxy(@NonNull ImageProxy imageProxy) {
        if (handled.get() || imageProxy.getImage() == null) {
            imageProxy.close();
            return;
        }
        InputImage inputImage = InputImage.fromMediaImage(
                imageProxy.getImage(),
                imageProxy.getImageInfo().getRotationDegrees()
        );
        barcodeScanner.process(inputImage)
                .addOnSuccessListener(this::processBarcodes)
                .addOnCompleteListener(task -> imageProxy.close());
    }

    private void scanFromGalleryUri(@Nullable Uri uri) {
        if (uri == null) return;
        try {
            InputImage image = InputImage.fromFilePath(this, uri);
            barcodeScanner.process(image)
                    .addOnSuccessListener(barcodes -> {
                        if (barcodes == null || barcodes.isEmpty()) {
                            Toast.makeText(this, "No QR code found in the selected image.", Toast.LENGTH_SHORT).show();
                        } else {
                            processBarcodes(barcodes);
                        }
                    })
                    .addOnFailureListener(e ->
                            Toast.makeText(this, "Failed to scan image: " + e.getMessage(), Toast.LENGTH_LONG).show());
        } catch (Exception e) {
            Toast.makeText(this, "Could not open image: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void processBarcodes(List<Barcode> barcodes) {
        if (handled.get() || barcodes == null) return;
        for (Barcode barcode : barcodes) {
            String raw = barcode.getRawValue();
            if (raw == null) continue;
            if (OtpUriParser.isGoogleMigrationUri(raw)) {
                if (handled.compareAndSet(false, true)) {
                    Intent preview = new Intent(this, MigrationPreviewActivity.class);
                    preview.putExtra(MigrationPreviewActivity.EXTRA_MIGRATION_URI, raw);
                    startActivity(preview);
                    finish();
                }
                return;
            }
            if (OtpUriParser.isOtpAuthUri(raw)) {
                if (handled.compareAndSet(false, true)) {
                    try {
                        OtpAccount account = OtpUriParser.parse(raw);
                        AccountRepository.getInstance(this).upsertAccount(account);
                        Toast.makeText(this, "Added " + account.getDisplayIssuer(), Toast.LENGTH_SHORT).show();
                        finish();
                    } catch (Exception e) {
                        handled.set(false);
                        Toast.makeText(this, "Invalid QR code: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                }
                return;
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (cameraExecutor != null) {
            cameraExecutor.shutdown();
        }
        if (barcodeScanner != null) {
            barcodeScanner.close();
        }
    }
}
