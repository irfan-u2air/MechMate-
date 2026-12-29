package com.example.mechmate.activities;

import android.Manifest;
import android.content.pm.PackageManager;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Environment;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.example.mechmate.R;
import com.example.mechmate.models.Booking;

import java.io.File;
import java.io.IOException;
import java.util.UUID;

public class CreateBookingActivity extends AppCompatActivity {

    private static final int PERMISSION_REQ_CODE = 301;

    private EditText etWorkshopName, etVehicleModel, etIssueNotes;
    private ImageView ivDamagePreview;
    private TextView tvAudioStatus;
    private Button btnCapturePhoto, btnRecordAudio, btnPlayAudio, btnSubmitBooking;

    private Uri photoUri;
    private File audioFile;
    private MediaRecorder mediaRecorder;
    private MediaPlayer mediaPlayer;
    private CountDownTimer recordingTimer;
    private boolean isRecording = false;

    private final ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (success && photoUri != null) {
                    ivDamagePreview.setImageURI(photoUri);
                } else {
                    Toast.makeText(this, "Photo capture cancelled", Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.createbookingactivity);

        etWorkshopName = findViewById(R.id.etWorkshopName);
        etVehicleModel = findViewById(R.id.etVehicleModel);
        etIssueNotes = findViewById(R.id.etIssueNotes);
        ivDamagePreview = findViewById(R.id.ivDamagePreview);
        tvAudioStatus = findViewById(R.id.tvAudioStatus);
        btnCapturePhoto = findViewById(R.id.btnCapturePhoto);
        btnRecordAudio = findViewById(R.id.btnRecordAudio);
        btnPlayAudio = findViewById(R.id.btnPlayAudio);
        btnSubmitBooking = findViewById(R.id.btnSubmitBooking);

        String prefilledWorkshop = getIntent().getStringExtra("workshop_name");
        if (!TextUtils.isEmpty(prefilledWorkshop)) {
            etWorkshopName.setText(prefilledWorkshop);
        }

        ensurePermissions();

        btnCapturePhoto.setOnClickListener(v -> launchCamera());
        btnRecordAudio.setOnClickListener(v -> toggleTenSecondRecording());
        btnPlayAudio.setOnClickListener(v -> playRecordedAudio());
        btnSubmitBooking.setOnClickListener(v -> validateAndSaveDraft());
    }

    private void ensurePermissions() {
        String[] needed = {Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO};
        boolean missing = false;
        for (String p : needed) {
            if (ContextCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED) {
                missing = true;
                break;
            }
        }
        if (missing) {
            ActivityCompat.requestPermissions(this, needed, PERMISSION_REQ_CODE);
        }
    }

    private void launchCamera() {
        try {
            File dir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
            if (dir == null) {
                Toast.makeText(this, "Storage unavailable", Toast.LENGTH_SHORT).show();
                return;
            }
            File photoFile = File.createTempFile("damage_", ".jpg", dir);
            photoUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", photoFile);
            takePictureLauncher.launch(photoUri);
        } catch (IOException e) {
            Toast.makeText(this, "Cannot create photo file", Toast.LENGTH_SHORT).show();
        }
    }

    private void toggleTenSecondRecording() {
        if (isRecording) {
            stopRecording();
            return;
        }
        try {
            File dir = getExternalFilesDir(Environment.DIRECTORY_MUSIC);
            if (dir == null) {
                Toast.makeText(this, "Storage unavailable", Toast.LENGTH_SHORT).show();
                return;
            }
            audioFile = File.createTempFile("engine_noise_", ".m4a", dir);

            mediaRecorder = new MediaRecorder();
            mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            mediaRecorder.setOutputFile(audioFile.getAbsolutePath());
            mediaRecorder.prepare();
            mediaRecorder.start();

            isRecording = true;
            btnRecordAudio.setText("Stop (10s)");
            btnPlayAudio.setEnabled(false);

            recordingTimer = new CountDownTimer(10000, 1000) {
                @Override
                public void onTick(long millisUntilFinished) {
                    if (isRecording) {
                        tvAudioStatus.setText("Recording engine noise... " + (millisUntilFinished / 1000) + "s");
                    }
                }

                @Override
                public void onFinish() {
                    if (isRecording) {
                        stopRecording();
                    }
                }
            };
            recordingTimer.start();
        } catch (IOException | IllegalStateException e) {
            Toast.makeText(this, "Audio recording failed", Toast.LENGTH_SHORT).show();
        }
    }

    private void stopRecording() {
        isRecording = false;
        if (recordingTimer != null) {
            recordingTimer.cancel();
            recordingTimer = null;
        }
        btnRecordAudio.setText("Record 10s Audio");
        if (mediaRecorder != null) {
            try {
                mediaRecorder.stop();
                mediaRecorder.release();
            } catch (RuntimeException ignored) {
            }
            mediaRecorder = null;
        }
        if (audioFile != null && audioFile.exists()) {
            tvAudioStatus.setText("Audio saved: " + audioFile.getName());
            btnPlayAudio.setEnabled(true);
        }
    }

    private void playRecordedAudio() {
        if (audioFile == null || !audioFile.exists()) return;
        releasePlayer();
        mediaPlayer = new MediaPlayer();
        try {
            mediaPlayer.setDataSource(audioFile.getAbsolutePath());
            mediaPlayer.prepare();
            mediaPlayer.start();
            tvAudioStatus.setText("Playing engine recording...");
            mediaPlayer.setOnCompletionListener(mp -> tvAudioStatus.setText("Playback finished"));
        } catch (IOException e) {
            Toast.makeText(this, "Cannot play audio", Toast.LENGTH_SHORT).show();
        }
    }

    private void validateAndSaveDraft() {
        String workshop = etWorkshopName.getText().toString().trim();
        String vehicle = etVehicleModel.getText().toString().trim();
        String notes = etIssueNotes.getText().toString().trim();

        if (TextUtils.isEmpty(workshop) || TextUtils.isEmpty(vehicle)) {
            Toast.makeText(this, "Workshop and vehicle model are required", Toast.LENGTH_SHORT).show();
            return;
        }

        String bookingId = UUID.randomUUID().toString();
        String photoPath = photoUri != null ? photoUri.toString() : "";
        String audioPath = audioFile != null ? audioFile.getAbsolutePath() : "";

        Booking draft = new Booking(
                bookingId, "local_user", workshop, vehicle, notes,
                photoPath, audioPath, "Pending (Local)", System.currentTimeMillis()
        );

        Toast.makeText(this, "Draft ready: " + draft.bookingId.substring(0, 8), Toast.LENGTH_SHORT).show();
        finish();
    }

    private void releasePlayer() {
        if (mediaPlayer != null) {
            mediaPlayer.release();
            mediaPlayer = null;
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (isRecording) stopRecording();
        releasePlayer();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQ_CODE) {
            Toast.makeText(this, "Permissions updated", Toast.LENGTH_SHORT).show();
        }
    }
}
