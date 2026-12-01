package br.com.turnoseguro.app;

import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

final class PendingAccess {
    static final String WAITING_EMAIL = "aguardando_email";
    static final String WAITING_APPROVAL = "aguardando_aprovacao";
    static final String APPROVED = "aprovada";
    static final String COLLECTION = "solicitacoesAcesso";
    private enum SyncResult { CREATED, CURRENT, EMAIL_CHANGED }

    private final View panel;
    private final TextView status;
    private final TextView feedback;
    private final Button refresh;
    private final Button resend;
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private FirebaseUser user;
    private int generation;

    PendingAccess(View panel) {
        this.panel = panel;
        status = panel.findViewById(R.id.access_status);
        feedback = panel.findViewById(R.id.access_feedback);
        refresh = panel.findViewById(R.id.access_refresh);
        resend = panel.findViewById(R.id.access_resend);
        refresh.setOnClickListener(view -> refresh());
        resend.setOnClickListener(view -> sendVerification(generation));
    }

    void show(FirebaseUser signedInUser) {
        if (user != null && user.getUid().equals(signedInUser.getUid())) {
            return;
        }
        user = signedInUser;
        generation++;
        panel.setVisibility(View.VISIBLE);
        resend.setVisibility(View.GONE);
        refresh();
    }

    void hide() {
        generation++;
        user = null;
        panel.setVisibility(View.GONE);
    }

    private void refresh() {
        FirebaseUser current = user;
        if (current == null) {
            return;
        }
        int request = generation;
        setBusy(true);
        status.setText(R.string.access_loading);
        feedback.setText("");
        current.reload().addOnCompleteListener(reload -> {
            if (generation != request) {
                return;
            }
            if (!reload.isSuccessful() || current.getEmail() == null) {
                showFailure();
                return;
            }
            current.getIdToken(true).addOnCompleteListener(token -> {
                if (generation != request) {
                    return;
                }
                if (!token.isSuccessful()) {
                    showFailure();
                    return;
                }
                String email = current.getEmail();
                if (email == null) {
                    showFailure();
                    return;
                }
                boolean verified = Boolean.TRUE.equals(token.getResult().getClaims().get("email_verified"));
                syncRequest(current, email, verified, request);
            });
        });
    }

    private void syncRequest(FirebaseUser current, String email, boolean verified, int request) {
        var reference = db.collection(COLLECTION).document(current.getUid());
        db.runTransaction(transaction -> {
            var previous = transaction.get(reference);
            if (previous.exists()) {
                if (!Objects.equals(email, previous.get("email"))) {
                    return SyncResult.EMAIL_CHANGED;
                }
                if (verified && WAITING_EMAIL.equals(previous.get("estado"))) {
                    transaction.update(reference, "estado", WAITING_APPROVAL,
                            "emailConfirmadoEm", FieldValue.serverTimestamp());
                }
                return SyncResult.CURRENT;
            }
            Map<String, Object> data = new HashMap<>();
            data.put("email", email);
            data.put("estado", verified ? WAITING_APPROVAL : WAITING_EMAIL);
            data.put("solicitadoEm", FieldValue.serverTimestamp());
            if (verified) {
                data.put("emailConfirmadoEm", FieldValue.serverTimestamp());
            }
            transaction.set(reference, data);
            return SyncResult.CREATED;
        }).addOnCompleteListener(task -> {
            if (generation != request) {
                return;
            }
            if (!task.isSuccessful()) {
                Exception error = task.getException();
                showFailure(error instanceof FirebaseFirestoreException firestoreError
                        && firestoreError.getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED
                        ? R.string.access_rules_required : R.string.access_update_failed);
                return;
            }
            setBusy(false);
            if (task.getResult() == SyncResult.EMAIL_CHANGED) {
                status.setText(R.string.access_confirm_account_email);
                resend.setVisibility(View.GONE);
                return;
            }
            status.setText(verified ? R.string.access_pending_approval : R.string.access_unverified);
            resend.setVisibility(verified ? View.GONE : View.VISIBLE);
            if (task.getResult() == SyncResult.CREATED && !verified) {
                sendVerification(request);
            }
        });
    }

    private void sendVerification(int request) {
        if (user == null) {
            return;
        }
        setBusy(true);
        feedback.setText(R.string.access_email_sending);
        user.sendEmailVerification().addOnCompleteListener(task -> {
            if (generation != request) {
                return;
            }
            setBusy(false);
            feedback.setText(task.isSuccessful() ? R.string.access_email_sent : R.string.access_email_failed);
        });
    }

    private void showFailure() {
        showFailure(R.string.access_update_failed);
    }

    private void showFailure(int message) {
        setBusy(false);
        resend.setVisibility(View.GONE);
        status.setText(message);
    }

    private void setBusy(boolean busy) {
        refresh.setEnabled(!busy);
        resend.setEnabled(!busy);
    }
}
