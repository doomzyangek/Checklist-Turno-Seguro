package br.com.turnoseguro.app;

import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.Source;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

final class ChecklistWorkspace {
    private static final int MAX_ITEMS = 10;
    private static final int HISTORY_PAGE_SIZE = 30;
    private static final ZoneId FACTORY_ZONE = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter HISTORY_DATE =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm").withZone(FACTORY_ZONE);
    private static final String TYPE_PATTERN = "[a-z][a-z0-9-]{0,39}";

    private record ModelRow(EditText text, CheckBox critical, Button remove) {}
    private record AnswerRow(RadioGroup options, EditText observation, boolean critical) {}

    private enum MachineStatus {
        RELEASED(R.string.machine_status_released, R.color.released_green, R.color.released_text),
        BLOCKED(R.string.machine_status_blocked, R.color.blocked_red, R.color.error_text),
        ARCHIVED(R.string.machine_status_archived, R.color.status_neutral, R.color.text_primary),
        QUESTIONNAIRE_PENDING(R.string.machine_questionnaire_pending, R.color.status_neutral, R.color.text_primary),
        PENDING(R.string.machine_status_pending, R.color.status_neutral, R.color.text_primary);

        private final int label;
        private final int background;
        private final int foreground;

        MachineStatus(int label, int background, int foreground) {
            this.label = label;
            this.background = background;
            this.foreground = foreground;
        }
    }

    private static final DiffUtil.ItemCallback<DocumentSnapshot> MACHINE_DIFF = new DiffUtil.ItemCallback<>() {
        @Override
        public boolean areItemsTheSame(DocumentSnapshot oldItem, DocumentSnapshot newItem) {
            return oldItem.getId().equals(newItem.getId());
        }

        @Override
        public boolean areContentsTheSame(DocumentSnapshot oldItem, DocumentSnapshot newItem) {
            return Objects.equals(oldItem.getData(), newItem.getData());
        }
    };

    private final Handler clock = new Handler(Looper.getMainLooper());
    private final Runnable refreshDay = () -> showMachines();
    private final MainActivity activity;
    private final LinearLayout panel;
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final InspectionStore inspections = new InspectionStore(db);
    private final ArrayList<ModelRow> modelRows = new ArrayList<>();
    private final ArrayList<AnswerRow> answerRows = new ArrayList<>();

    private Bundle draft;
    private String uid;
    private String role;
    private String machineId;
    private String checklistType;
    private String checklistVersion;
    private boolean machineList;
    private boolean historyScreen;
    private int historyLimit = HISTORY_PAGE_SIZE;
    private ListenerRegistration machineDetailsListener;
    private String operationId;
    private EditText justification;
    private String blockedInspectionId;
    private ListenerRegistration machinesListener;
    private ListenerRegistration modelsListener;
    private EditText modelType;
    private int page;

    ChecklistWorkspace(MainActivity activity, LinearLayout panel, Bundle draft) {
        this.activity = activity;
        this.panel = panel;
        this.draft = draft;
    }

    void show(String userId, String profile) {
        if (!userId.equals(uid) || !profile.equals(role)) {
            Bundle restored = draft;
            clear();
            uid = userId;
            role = profile;
            if (restored != null && userId.equals(restored.getString("uid"))
                    && profile.equals(restored.getString("role"))) {
                draft = restored;
            }
        }
        panel.setVisibility(View.VISIBLE);
        if (panel.getChildCount() != 0) {
            if (machinesListener == null && historyScreen) {
                showHistory(machineId, historyLimit);
            } else if (machinesListener == null && machineList) {
                showMachines();
            }
            return;
        }
        if ("supervisor".equals(role)) {
            String restoredMachine = draft == null ? null : draft.getString("machine");
            if (restoredMachine != null && draft.getBoolean("historyScreen")) {
                showHistory(restoredMachine, draft.getInt("historyLimit", HISTORY_PAGE_SIZE));
            } else if (restoredMachine != null) {
                showRelease(restoredMachine, draft);
            } else if (draft != null && draft.getStringArrayList("items") != null) {
                showModelEditor(draft);
            } else {
                showMachines();
            }
        } else if (draft != null && draft.getString("machine") != null) {
            loadChecklist(draft.getString("machine"), draft);
        } else {
            showMachines();
        }
    }

    void pause() {
        stopMachines();
        panel.setVisibility(View.GONE);
    }

    void clear() {
        pause();
        uid = null;
        role = null;
        machineId = null;
        draft = null;
        resetPanel();
    }

    Bundle save() {
        if (uid == null) {
            return draft;
        }
        Bundle state = draft == null ? new Bundle() : new Bundle(draft);
        state.putString("uid", uid);
        state.putString("role", role);
        state.putString("machine", machineId);
        state.putBoolean("historyScreen", historyScreen);
        state.putInt("historyLimit", historyLimit);
        state.putString("operationId", operationId);
        if (justification != null) {
            state.putString("justification", justification.getText().toString());
            state.putString("blockedInspectionId", blockedInspectionId);
        }
        if (checklistType != null) {
            state.putString("checklistType", checklistType);
            state.putString("checklistVersion", checklistVersion);
        }
        if (modelType != null) {
            state.putString("type", modelType.getText().toString());
            ArrayList<String> texts = new ArrayList<>();
            boolean[] critical = new boolean[modelRows.size()];
            for (int i = 0; i < modelRows.size(); i++) {
                ModelRow row = modelRows.get(i);
                texts.add(row.text().getText().toString());
                critical[i] = row.critical().isChecked();
            }
            state.putStringArrayList("items", texts);
            state.putBooleanArray("critical", critical);
        }
        if (!answerRows.isEmpty()) {
            int[] choices = new int[answerRows.size()];
            ArrayList<String> notes = new ArrayList<>();
            for (int i = 0; i < answerRows.size(); i++) {
                AnswerRow row = answerRows.get(i);
                choices[i] = row.options().indexOfChild(
                        row.options().findViewById(row.options().getCheckedRadioButtonId()));
                notes.add(row.observation().getText().toString());
            }
            state.putIntArray("choices", choices);
            state.putStringArrayList("notes", notes);
        }
        return state;
    }

    private TextView showModelEditor(Bundle restored) {
        stopMachines();
        resetPanel();
        draft = null;
        machineId = null;
        button(panel, "Voltar para o painel").setOnClickListener(view -> showMachines());
        heading("Cadastrar modelo");
        modelType = field(panel, "Código do tipo (ex.: prensa)", 40, true);
        if (restored != null) {
            modelType.setText(restored.getString("type"));
        }
        LinearLayout items = new LinearLayout(activity);
        items.setOrientation(LinearLayout.VERTICAL);
        panel.addView(items);
        Button add = button(panel, "Adicionar item");
        TextView message = message();
        Button save = button(panel, "Salvar modelo");

        add.setOnClickListener(view -> addModelRow(items, add, "", false));
        ArrayList<String> texts = restored == null ? null : restored.getStringArrayList("items");
        boolean[] critical = restored == null ? null : restored.getBooleanArray("critical");
        if (texts == null || texts.isEmpty()) {
            addModelRow(items, add, "", false);
        } else {
            for (int i = 0; i < texts.size(); i++) {
                addModelRow(items, add, texts.get(i), critical != null && critical[i]);
            }
        }

        save.setOnClickListener(view -> {
            message.setText("");
            String type = modelType.getText().toString().trim();
            if (!type.matches(TYPE_PATTERN)) {
                modelType.setError("Comece com uma letra minúscula e use apenas letras minúsculas, números e hífen.");
                modelType.requestFocus();
                return;
            }
            ArrayList<Map<String, Object>> entries = new ArrayList<>();
            for (ModelRow row : modelRows) {
                String text = row.text().getText().toString().trim();
                if (text.isEmpty()) {
                    row.text().setError("Descreva o item.");
                    row.text().requestFocus();
                    return;
                }
                Map<String, Object> entry = new HashMap<>();
                entry.put("texto", text);
                entry.put("critico", row.critical().isChecked());
                entries.add(entry);
            }

            int requestPage = page;
            var reference = db.collection("modelos").document(type);
            setEditorEnabled(add, save, false);
            message.setText("Salvando modelo…");
            db.runTransaction(transaction -> {
                var current = transaction.get(reference);
                if (!current.exists()) {
                    transaction.set(reference, Collections.singletonMap("itens", entries));
                    return true;
                }
                if (!Boolean.TRUE.equals(current.get("arquivado"))) {
                    return false;
                }
                Map<String, Object> replacement = new HashMap<>();
                replacement.put("itens", entries);
                replacement.put("arquivado", false);
                replacement.put("atualizadoEm", FieldValue.serverTimestamp());
                transaction.set(reference, replacement);
                return true;
            }).addOnCompleteListener(task -> {
                if (requestPage != page || activity.isDestroyed()) {
                    return;
                }
                setEditorEnabled(add, save, true);
                if (!task.isSuccessful()) {
                    message.setText("Não foi possível salvar. Confira a conexão e as permissões.");
                } else if (Boolean.TRUE.equals(task.getResult())) {
                    showModelEditor(null).setText("Modelo salvo: " + type);
                } else {
                    message.setText("Já existe um modelo para esse tipo.");
                }
            });
        });
        return message;
    }

    private void setEditorEnabled(Button add, Button save, boolean enabled) {
        modelType.setEnabled(enabled);
        add.setEnabled(enabled && modelRows.size() < MAX_ITEMS);
        save.setEnabled(enabled);
        for (ModelRow row : modelRows) {
            row.text().setEnabled(enabled);
            row.critical().setEnabled(enabled);
            row.remove().setEnabled(enabled);
        }
    }

    private void addModelRow(LinearLayout items, Button add, String value, boolean checked) {
        if (modelRows.size() == MAX_ITEMS) {
            return;
        }
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.VERTICAL);
        EditText text = field(row, "Descrição do item", 160, true);
        text.setText(value);
        CheckBox critical = new CheckBox(activity);
        critical.setText("Item crítico");
        critical.setChecked(checked);
        row.addView(critical);
        Button remove = button(row, "Remover item");
        ModelRow item = new ModelRow(text, critical, remove);
        remove.setOnClickListener(view -> {
            if (modelRows.size() == 1) {
                text.setError("O modelo precisa ter pelo menos um item.");
                return;
            }
            items.removeView(row);
            modelRows.remove(item);
            add.setEnabled(true);
        });
        modelRows.add(item);
        items.addView(row);
        add.setEnabled(modelRows.size() < MAX_ITEMS);
    }

    private void showMachines() {
        showMachines("");
    }

    private void showMachines(String feedback) {
        stopMachines();
        resetPanel();
        machineId = null;
        draft = null;
        machineList = true;
        boolean supervisor = "supervisor".equals(role);
        TextView title = heading(activity.getString(supervisor
                ? R.string.machine_status_today : R.string.machine_picker_title));
        title.setTextSize(24);
        title.setTypeface(title.getTypeface(), Typeface.BOLD);
        if (supervisor) {
            TextView subtitle = message();
            subtitle.setText(R.string.machine_today);
            subtitle.setTextColor(activity.getColor(R.color.text_secondary));
            Button addModel = new Button(activity, null, 0, R.style.Widget_TurnoSeguro_OutlineButton);
            addModel.setText(R.string.create_model);
            addModel.setOnClickListener(view -> showModelEditor(null));
            LinearLayout.LayoutParams actionLayout = new LinearLayout.LayoutParams(-1, -2);
            actionLayout.topMargin = (int) (12 * panel.getResources().getDisplayMetrics().density);
            panel.addView(addModel, actionLayout);
        }
        if (!feedback.isEmpty()) {
            message().setText(feedback);
        }
        TextView message = message();
        message.setText("Carregando máquinas…");
        message.setTextColor(activity.getColor(R.color.text_secondary));
        RecyclerView list = new RecyclerView(activity);
        list.setLayoutManager(new LinearLayoutManager(activity));
        list.setNestedScrollingEnabled(false);
        MachineAdapter adapter = new MachineAdapter(supervisor);
        list.setAdapter(adapter);
        panel.addView(list, new LinearLayout.LayoutParams(-1, -2));
        if (panel.getVisibility() != View.VISIBLE) {
            return;
        }
        ZonedDateTime now = ZonedDateTime.now(FACTORY_ZONE);
        ZonedDateTime midnight = now.toLocalDate().plusDays(1).atStartOfDay(FACTORY_ZONE);
        clock.postDelayed(refreshDay, Duration.between(now, midnight).toMillis() + 100);
        int requestPage = page;
        machinesListener = db.collection("maquinas").orderBy("nome")
                .addSnapshotListener(MetadataChanges.INCLUDE, (snapshot, error) -> {
                    if (requestPage != page || machinesListener == null) {
                        return;
                    }
                    if (error != null || snapshot == null) {
                        message.setVisibility(View.VISIBLE);
                        message.setText("Não foi possível carregar as máquinas.");
                        adapter.submitList(Collections.emptyList());
                        return;
                    }
                    boolean fromCache = snapshot.getMetadata().isFromCache();
                    List<DocumentSnapshot> rows = new ArrayList<>();
                    if (!fromCache) {
                        for (DocumentSnapshot row : snapshot) {
                            if (supervisor || !Boolean.TRUE.equals(row.get("arquivada"))) {
                                rows.add(row);
                            }
                        }
                    }
                    message.setText(fromCache
                            ? "Aguardando dados atualizados do Firestore…"
                            : rows.isEmpty() ? "Nenhuma máquina disponível." : "");
                    message.setVisibility(fromCache || rows.isEmpty() ? View.VISIBLE : View.GONE);
                    adapter.submitList(rows);
                });
        if (!supervisor) {
            modelsListener = db.collection("modelos").addSnapshotListener(MetadataChanges.INCLUDE, (snapshot, error) -> {
                if (requestPage != page || modelsListener == null || error != null || snapshot == null
                        || snapshot.getMetadata().isFromCache()) {
                    return;
                }
                Set<String> available = new HashSet<>();
                for (DocumentSnapshot model : snapshot) {
                    if (!Boolean.TRUE.equals(model.get("arquivado"))
                            && model.get("itens") instanceof List<?> items && !items.isEmpty()) {
                        available.add(model.getId());
                    }
                }
                adapter.showAvailability(available);
            });
        }
    }

    private void loadChecklist(String id, Bundle restored) {
        stopMachines();
        resetPanel();
        machineId = id;
        draft = restored;
        operationId = restored == null ? null : restored.getString("operationId");
        Button back = new Button(activity, null, 0, R.style.Widget_TurnoSeguro_TextButton);
        back.setText(R.string.checklist_back);
        panel.addView(back, new LinearLayout.LayoutParams(-2, -2));
        back.setOnClickListener(view -> showMachines());
        TextView message = message();
        message.setText("Carregando checklist…");
        int requestPage = page;
        db.collection("maquinas").document(id).get(Source.SERVER).addOnCompleteListener(machineTask -> {
            if (requestPage != page || activity.isDestroyed()) {
                return;
            }
            DocumentSnapshot machine = machineTask.isSuccessful() ? machineTask.getResult() : null;
            if (machine == null || !(machine.get("tipo") instanceof String type)
                    || !type.matches(TYPE_PATTERN)) {
                showLoadError(message, id, restored, "Máquina indisponível. Confira o cadastro e a conexão.");
                return;
            }
            if (Boolean.TRUE.equals(machine.get("arquivada"))) {
                message.setText(R.string.machine_status_archived);
                return;
            }
            if (InspectionStore.BLOCKED.equals(machine.get("status")) && operationId == null) {

                String motivo = machine.getString("motivoBloqueio");

                message.setText(
                        "Máquina bloqueada.\n\n"
                                + "Motivo do bloqueio:\n"
                                + (motivo != null && !motivo.isEmpty()
                                ? motivo : "Não informado")
                                + "\n\nSolicite a liberação ao supervisor."
                );

                return;
            }
            db.collection("modelos").document(type).get(Source.SERVER).addOnCompleteListener(modelTask -> {
                if (requestPage != page || activity.isDestroyed()) {
                    return;
                }
                if (!modelTask.isSuccessful()) {
                    showLoadError(message, id, restored, "Não foi possível carregar o modelo.");
                    return;
                }
                var model = modelTask.getResult();
                if (Boolean.TRUE.equals(model.get("arquivado"))
                        || !(model.get("itens") instanceof List<?> items) || items.isEmpty()) {
                    message.setText(R.string.machine_questionnaire_pending);
                    return;
                }
                message.setVisibility(View.GONE);
                Object name = machine.get("nome");
                TextView title = heading(name instanceof String label ? label : id);
                title.setTextSize(28);
                title.setTypeface(title.getTypeface(), Typeface.BOLD);
                checklistType = type;
                checklistVersion = String.valueOf(model.get("atualizadoEm"));
                Bundle matchingDraft = restored != null && type.equals(restored.getString("checklistType"))
                        && checklistVersion.equals(restored.getString("checklistVersion"))
                        ? restored : null;
                if (matchingDraft == null) {
                    operationId = null;
                }
                for (int i = 0; i < items.size(); i++) {
                    if (!(items.get(i) instanceof Map<?, ?> item)
                            || !(item.get("texto") instanceof String text)
                            || !(item.get("critico") instanceof Boolean critical)) {
                        showLoadError(message, id, restored, "O modelo está incompleto.");
                        return;
                    }
                    addAnswer(text, critical, i, matchingDraft);
                }
                TextView validation = message();
                validation.setVisibility(View.GONE);
                Button send = button(panel, activity.getString(R.string.checklist_send));
                LinearLayout.LayoutParams sendLayout = new LinearLayout.LayoutParams(-1, -2);
                sendLayout.topMargin = dp(16);
                send.setLayoutParams(sendLayout);
                send.setOnClickListener(view -> sendInspection(send, validation, items));
            });
        });
    }

    private void showLoadError(TextView message, String id, Bundle restored, String text) {
        message.setVisibility(View.VISIBLE);
        message.setTextColor(activity.getColor(R.color.error_text));
        message.setText(text);
        button(panel, "Tentar novamente").setOnClickListener(view -> loadChecklist(id, restored));
    }

    private void addAnswer(String text, boolean critical, int index, Bundle restored) {
        View card = LayoutInflater.from(activity).inflate(R.layout.item_checklist_question, panel, false);
        TextView title = card.findViewById(R.id.question_title);
        title.setText(activity.getString(R.string.checklist_item, index + 1, text));
        card.findViewById(R.id.question_critical).setVisibility(critical ? View.VISIBLE : View.GONE);
        RadioGroup options = card.findViewById(R.id.question_options);
        addAnswerOption(options, R.string.checklist_conforming, R.color.released_green, R.color.released_text);
        addAnswerOption(options, R.string.checklist_nonconforming, R.color.blocked_red, R.color.error_text);

        View observationGroup = card.findViewById(R.id.question_observation_group);
        EditText note = card.findViewById(R.id.question_observation);
        note.setId(View.generateViewId());
        card.findViewById(R.id.question_observation_label).setLabelFor(note.getId());
        options.setOnCheckedChangeListener((group, selected) -> {
            boolean nonconforming = selected == group.getChildAt(1).getId();
            observationGroup.setVisibility(nonconforming ? View.VISIBLE : View.GONE);
            if (!nonconforming) {
                note.clearFocus();
            }
            note.setError(null);
        });
        answerRows.add(new AnswerRow(options, note, critical));
        panel.addView(card);
        int[] choices = restored == null ? null : restored.getIntArray("choices");
        ArrayList<String> notes = restored == null ? null : restored.getStringArrayList("notes");
        if (choices != null && index < choices.length && choices[index] >= 0) {
            options.check(options.getChildAt(choices[index]).getId());
        }
        if (notes != null && index < notes.size()) {
            note.setText(notes.get(index));
        }
    }

    private void addAnswerOption(RadioGroup group, int label, int selectedFill, int selectedText) {
        RadioButton option = new RadioButton(activity);
        option.setId(View.generateViewId());
        option.setSaveEnabled(false);
        option.setText(label);
        option.setTextSize(16);
        option.setMinHeight(dp(48));
        option.setPaddingRelative(dp(12), dp(8), dp(12), dp(8));

        int[] checked = {android.R.attr.state_checked};
        int[][] states = {checked, new int[]{}};
        int highlight = activity.getColor(selectedText);
        option.setTextColor(new ColorStateList(states,
                new int[]{highlight, activity.getColor(R.color.text_primary)}));
        option.setButtonTintList(new ColorStateList(states,
                new int[]{highlight, activity.getColor(R.color.text_secondary)}));

        StateListDrawable background = new StateListDrawable();
        background.addState(new int[]{android.R.attr.state_checked, android.R.attr.state_focused},
                answerBackground(selectedFill, R.color.action_primary));
        background.addState(checked, answerBackground(selectedFill, selectedText));
        background.addState(new int[]{android.R.attr.state_focused},
                answerBackground(R.color.status_neutral, R.color.action_primary));
        background.addState(new int[]{}, answerBackground(R.color.status_neutral, R.color.divider));
        option.setBackground(background);

        RadioGroup.LayoutParams layout = new RadioGroup.LayoutParams(-1, -2);
        if (group.getChildCount() > 0) {
            layout.topMargin = dp(8);
        }
        group.addView(option, layout);
    }

    private GradientDrawable answerBackground(int fill, int border) {
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(dp(10));
        shape.setColor(activity.getColor(fill));
        shape.setStroke(dp(1), activity.getColor(border));
        return shape;
    }

    private int dp(int value) {
        return Math.round(value * panel.getResources().getDisplayMetrics().density);
    }

    private void showChecklistFeedback(TextView feedback, String text, boolean error) {
        feedback.setVisibility(View.VISIBLE);
        feedback.setTextColor(activity.getColor(error ? R.color.error_text : R.color.text_secondary));
        feedback.setText(text);
    }

    private void sendInspection(Button send, TextView validation, List<?> items) {
        List<Map<String, Object>> answers = new ArrayList<>();
        boolean criticalFailure = false;
        for (int i = 0; i < answerRows.size(); i++) {
            AnswerRow row = answerRows.get(i);
            int selected = row.options().getCheckedRadioButtonId();
            if (selected == -1) {
                showChecklistFeedback(validation, "Responda ao item " + (i + 1) + ".", true);
                row.options().getChildAt(0).requestFocus();
                return;
            }
            boolean conforming = selected == row.options().getChildAt(0).getId();
            String note = conforming ? "" : row.observation().getText().toString().trim();
            if (!conforming && note.isEmpty()) {
                row.observation().setError("Explique a não conformidade.");
                row.observation().requestFocus();
                showChecklistFeedback(validation, "Informe uma observação no item " + (i + 1) + ".", true);
                return;
            }
            criticalFailure |= !conforming && row.critical();
            Map<String, Object> answer = new HashMap<>();
            answer.put("conforme", conforming);
            answer.put("observacao", note);
            answers.add(answer);
        }
        var user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || !uid.equals(user.getUid()) || user.getEmail() == null) {
            showChecklistFeedback(validation, "Entre novamente para enviar a inspeção.", true);
            return;
        }
        if (operationId == null) {
            operationId = db.collection("inspecoes").document().getId();
        }
        int requestPage = page;
        send.setEnabled(false);
        showChecklistFeedback(validation, "Enviando inspeção…", false);
        inspections.send(machineId, checklistType, uid, user.getEmail(), operationId, items, answers,
                criticalFailure).addOnCompleteListener(task -> {
                    if (requestPage != page || activity.isDestroyed()) {
                        return;
                    }
                    if (!task.isSuccessful()) {
                        send.setEnabled(true);
                        showChecklistFeedback(validation,
                                "Não foi possível confirmar o envio. Confira a conexão e tente novamente.", true);
                        return;
                    }
                    switch (task.getResult()) {
                        case BLOCKED -> showMachines("Inspeção registrada. Máquina bloqueada.");
                        case RELEASED -> showMachines("Inspeção registrada. Máquina liberada.");
                        case ALREADY_BLOCKED -> showChecklistFeedback(validation,
                                "A máquina já está bloqueada. Aguarde a liberação.", true);
                        case MODEL_CHANGED -> showChecklistFeedback(validation,
                                "O modelo mudou. Volte e abra o checklist novamente.", true);
                        case MACHINE_ARCHIVED -> showChecklistFeedback(validation,
                                "A máquina foi arquivada. Volte à lista de máquinas.", true);
                        default -> throw new IllegalStateException("Resultado inesperado");
                    }
                });
    }

    private void showHistory(String id, int limit) {
        stopMachines();
        resetPanel();
        draft = null;
        machineId = id;
        historyScreen = true;
        historyLimit = limit;
        button(panel, "Voltar para o painel").setOnClickListener(view -> showMachines());
        TextView title = heading("Histórico da máquina");
        Button unlock = button(panel, "Desbloquear máquina");
        unlock.setVisibility(View.GONE);
        unlock.setOnClickListener(view -> showRelease(id, null));

        TextView status = message();
        status.setText("Carregando inspeções…");
        RecyclerView list = new RecyclerView(activity);
        list.setLayoutManager(new LinearLayoutManager(activity));
        list.setNestedScrollingEnabled(false);
        panel.addView(list, new LinearLayout.LayoutParams(-1, -2));
        Button more = button(panel, "Mostrar mais inspeções");
        more.setVisibility(View.GONE);
        more.setOnClickListener(view -> showHistory(id, limit + HISTORY_PAGE_SIZE));
        if (panel.getVisibility() != View.VISIBLE) {
            return;
        }

        int requestPage = page;
        machineDetailsListener = db.collection("maquinas").document(id)
                .addSnapshotListener(MetadataChanges.INCLUDE, (machine, error) -> {
                    if (requestPage != page || machineDetailsListener == null) {
                        return;
                    }
                    boolean current = error == null && machine != null && machine.exists()
                            && !machine.getMetadata().isFromCache();
                    Object name = current ? machine.get("nome") : null;
                    title.setText("Histórico · " + (name instanceof String label ? label : id));
                    boolean blocked = current && !Boolean.TRUE.equals(machine.get("arquivada"))
                            && InspectionStore.BLOCKED.equals(machine.get("status"));
                    unlock.setVisibility(blocked ? View.VISIBLE : View.GONE);
                });
        machinesListener = db.collection("inspecoes")
                .whereEqualTo("maquinaId", id)
                .orderBy("data", Query.Direction.DESCENDING)
                .limit((long) limit + 1)
                .addSnapshotListener(MetadataChanges.INCLUDE, (snapshot, error) -> {
                    if (requestPage != page || machinesListener == null) {
                        return;
                    }
                    boolean ready = error == null && snapshot != null
                            && !snapshot.getMetadata().isFromCache();
                    if (!ready) {
                        status.setText(error != null ? "Não foi possível carregar o histórico."
                                : "Aguardando dados atualizados do Firestore…");
                        list.setAdapter(null);
                        more.setVisibility(View.GONE);
                        return;
                    }
                    List<DocumentSnapshot> rows = snapshot.getDocuments();
                    status.setText(rows.isEmpty() ? "Nenhuma inspeção registrada para esta máquina." : "");
                    list.setAdapter(new HistoryAdapter(rows.subList(0, Math.min(limit, rows.size()))));
                    more.setVisibility(rows.size() > limit ? View.VISIBLE : View.GONE);
                });
    }

    private void showRelease(String id, Bundle restored) {
        stopMachines();
        resetPanel();
        machineId = id;
        draft = restored;
        operationId = restored == null ? null : restored.getString("operationId");
        button(panel, "Voltar para o histórico").setOnClickListener(view -> showHistory(id, HISTORY_PAGE_SIZE));
        TextView status = message();
        status.setText("Carregando máquina…");
        int requestPage = page;
        db.collection("maquinas").document(id).get(Source.SERVER).addOnCompleteListener(task -> {
            if (requestPage != page || activity.isDestroyed()) {
                return;
            }
            if (!task.isSuccessful()) {
                status.setText("Não foi possível consultar a máquina.");
                button(panel, "Tentar novamente").setOnClickListener(view -> showRelease(id, restored));
                return;
            }
            DocumentSnapshot machine = task.getResult();
            if (Boolean.TRUE.equals(machine.get("arquivada"))) {
                status.setText(R.string.machine_status_archived);
                return;
            }
            if (!InspectionStore.BLOCKED.equals(machine.get("status"))
                    || !(machine.get("ultimaInspecaoId") instanceof String inspectionId)) {
                status.setText("Esta máquina já foi liberada ou está sem registro de bloqueio.");
                return;
            }
            if (restored != null && !inspectionId.equals(restored.getString("blockedInspectionId"))) {
                operationId = null;
            }
            blockedInspectionId = inspectionId;
            status.setText("");
            Object name = machine.get("nome");
            heading("Desbloquear " + (name instanceof String label ? label : id));
            justification = field(panel, "Justificativa obrigatória", 500, false);
            if (restored != null && inspectionId.equals(restored.getString("blockedInspectionId"))) {
                justification.setText(restored.getString("justification"));
            }
            Button release = button(panel, "Confirmar desbloqueio");
            release.setOnClickListener(view -> releaseMachine(release, status));
        });
    }

    private void releaseMachine(Button release, TextView status) {
        String reason = justification.getText().toString().trim();
        if (reason.isEmpty()) {
            justification.setError("Informe a justificativa.");
            justification.requestFocus();
            return;
        }
        if (operationId == null) {
            operationId = db.collection("liberacoes").document().getId();
        }
        int requestPage = page;
        release.setEnabled(false);
        status.setText("Registrando liberação…");
        inspections.release(machineId, blockedInspectionId, uid, operationId, reason)
                .addOnCompleteListener(task -> {
                    if (requestPage != page || activity.isDestroyed()) {
                        return;
                    }
                    if (!task.isSuccessful()) {
                        release.setEnabled(true);
                        status.setText("Não foi possível confirmar a liberação. Tente novamente.");
                    } else if (task.getResult() == InspectionStore.Result.RELEASED) {
                        showMachines("Máquina liberada. Justificativa registrada.");
                    } else {
                        status.setText("O bloqueio mudou. Volte à lista e consulte a máquina novamente.");
                    }
                });
    }

    private void resetPanel() {
        page++;
        panel.removeAllViews();
        ScrollView screen = activity.findViewById(R.id.screen_root);
        screen.scrollTo(0, 0);
        modelType = null;
        checklistType = null;
        checklistVersion = null;
        machineList = false;
        historyScreen = false;
        historyLimit = HISTORY_PAGE_SIZE;
        operationId = null;
        justification = null;
        blockedInspectionId = null;
        modelRows.clear();
        answerRows.clear();
    }

    private void stopMachines() {
        clock.removeCallbacks(refreshDay);
        if (machineDetailsListener != null) {
            machineDetailsListener.remove();
            machineDetailsListener = null;
        }
        if (machinesListener != null) {
            machinesListener.remove();
            machinesListener = null;
        }
        if (modelsListener != null) {
            modelsListener.remove();
            modelsListener = null;
        }
    }

    private TextView heading(String text) {
        TextView heading = message();
        heading.setText(text);
        heading.setTextSize(19);
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            heading.setAccessibilityHeading(true);
        }
        return heading;
    }

    private TextView message() {
        TextView view = new TextView(activity);
        view.setTextColor(activity.getColor(R.color.text_primary));
        view.setTextSize(16);
        view.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        panel.addView(view);
        return view;
    }

    private Button button(ViewGroup parent, String text) {
        Button button = new Button(activity, null, 0, R.style.Widget_TurnoSeguro_PrimaryButton);
        button.setText(text);
        parent.addView(button, new ViewGroup.LayoutParams(-1, -2));
        return button;
    }

    private EditText field(ViewGroup parent, String hint, int limit, boolean singleLine) {
        EditText field = new EditText(activity);
        field.setHint(hint);
        field.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | (singleLine ? 0 : android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE));
        field.setSingleLine(singleLine);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});
        parent.addView(field, new ViewGroup.LayoutParams(-1, -2));
        return field;
    }

    private static MachineStatus dailyStatus(DocumentSnapshot machine) {
        if (Boolean.TRUE.equals(machine.get("arquivada"))) {
            return MachineStatus.ARCHIVED;
        }
        if (InspectionStore.BLOCKED.equals(machine.get("status"))) {
            return MachineStatus.BLOCKED;
        }
        Object inspectedAt = machine.get("ultimaInspecaoEm");
        if (InspectionStore.RELEASED.equals(machine.get("status"))
                && inspectedAt instanceof Timestamp time
                && LocalDate.now(FACTORY_ZONE).equals(time.toDate().toInstant().atZone(FACTORY_ZONE).toLocalDate())) {
            return MachineStatus.RELEASED;
        }
        return MachineStatus.PENDING;
    }

    private final class HistoryAdapter extends RecyclerView.Adapter<HistoryHolder> {
        private final List<DocumentSnapshot> rows;

        HistoryAdapter(List<DocumentSnapshot> rows) {
            this.rows = rows;
        }

        @Override
        public HistoryHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            TextView row = new TextView(parent.getContext());
            row.setTextColor(activity.getColor(R.color.text_primary));
            row.setTextSize(16);
            row.setMinHeight((int) (72 * row.getResources().getDisplayMetrics().density));
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            return new HistoryHolder(row);
        }

        @Override
        public void onBindViewHolder(HistoryHolder holder, int position) {
            DocumentSnapshot inspection = rows.get(position);
            Object email = inspection.get("operadorEmail");
            Object uid = inspection.get("operadorUid");
            Object date = inspection.get("data");
            Object result = inspection.get("resultado");
            String operator = email instanceof String address && !address.isEmpty()
                    ? address : uid instanceof String id ? id : "Operador desconhecido";
            String when = date instanceof Timestamp time
                    ? HISTORY_DATE.format(time.toDate().toInstant()) : "Data indisponível";
            String outcome = InspectionStore.BLOCKED.equals(result) ? "Bloqueada"
                    : InspectionStore.RELEASED.equals(result) ? "Liberada" : "Resultado indisponível";
            StringBuilder detalhes = new StringBuilder();

            Object respostas = inspection.get("respostas");
            Object itens = inspection.get("itens");

            if (respostas instanceof List<?> listaRespostas
                    && itens instanceof List<?> listaItens) {

                for (int i = 0; i < Math.min(listaRespostas.size(), listaItens.size()); i++) {

                    if (listaRespostas.get(i) instanceof Map<?, ?> resposta
                            && listaItens.get(i) instanceof Map<?, ?> item) {

                        Object observacao = resposta.get("observacao");

                        if (Boolean.FALSE.equals(resposta.get("conforme"))
                                && observacao instanceof String texto
                                && !texto.isEmpty()) {

                            detalhes.append("\n\n")
                                    .append(item.get("texto"))
                                    .append("\nObservação: ")
                                    .append(texto);
                        }
                    }
                }
            }

            holder.row.setText(operator + "\n" + when
                    + " · " + outcome + detalhes.toString());
        }

        @Override
        public int getItemCount() {
            return rows.size();
        }
    }

    private static final class HistoryHolder extends RecyclerView.ViewHolder {
        private final TextView row;

        HistoryHolder(TextView row) {
            super(row);
            this.row = row;
        }
    }

    private final class MachineAdapter extends ListAdapter<DocumentSnapshot, MachineHolder> {
        private final boolean supervisor;
        private Set<String> readyTypes;

        MachineAdapter(boolean supervisor) {
            super(MACHINE_DIFF);
            this.supervisor = supervisor;
        }

        void showAvailability(Set<String> available) {
            if (!available.equals(readyTypes)) {
                readyTypes = available;
                notifyItemRangeChanged(0, getItemCount());
            }
        }

        @Override
        public MachineHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            View card = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_machine_card, parent, false);
            return new MachineHolder(card);
        }

        @Override
        public void onBindViewHolder(MachineHolder holder, int position) {
            DocumentSnapshot machine = getItem(position);
            String name = machine.get("nome") instanceof String text ? text : machine.getId();
            String type = machine.get("tipo") instanceof String value ? value.trim().replace('-', ' ') : "";
            if (!type.isEmpty()) {
                type = Character.toUpperCase(type.charAt(0)) + type.substring(1);
            }
            MachineStatus status = dailyStatus(machine);
            if (readyTypes != null && status != MachineStatus.BLOCKED
                    && !readyTypes.contains(machine.get("tipo"))) {
                status = MachineStatus.QUESTIONNAIRE_PENDING;
            }
            String statusLabel = activity.getString(status.label);
            holder.name.setText(name);
            holder.type.setText(type);
            holder.type.setVisibility(type.isEmpty() ? View.GONE : View.VISIBLE);
            holder.status.setText(statusLabel);
            holder.status.setBackgroundTintList(ColorStateList.valueOf(activity.getColor(status.background)));
            holder.status.setTextColor(activity.getColor(status.foreground));

            boolean blocked = status == MachineStatus.BLOCKED;
            String reason = "";
            if (blocked) {
                Object stored = machine.get("motivoBloqueio");
                String detail = stored instanceof String value && !value.trim().isEmpty()
                        ? value : activity.getString(R.string.machine_block_reason_missing);
                reason = activity.getString(R.string.machine_block_reason, detail);
            }
            holder.reason.setText(reason);
            holder.reason.setVisibility(blocked ? View.VISIBLE : View.GONE);

            String description = type.isEmpty()
                    ? activity.getString(R.string.machine_card_accessibility, name, statusLabel)
                    : activity.getString(R.string.machine_card_accessibility_with_type, name, type, statusLabel);
            holder.itemView.setContentDescription(blocked
                    ? activity.getString(R.string.machine_card_accessibility_reason, description, reason)
                    : description);
            holder.itemView.setOnClickListener(view -> {
                if (supervisor) {
                    showHistory(machine.getId(), HISTORY_PAGE_SIZE);
                } else {
                    loadChecklist(machine.getId(), null);
                }
            });
        }

    }

    private static final class MachineHolder extends RecyclerView.ViewHolder {
        private final TextView name;
        private final TextView type;
        private final TextView status;
        private final TextView reason;

        MachineHolder(View card) {
            super(card);
            name = card.findViewById(R.id.machine_name);
            type = card.findViewById(R.id.machine_type);
            status = card.findViewById(R.id.machine_status);
            reason = card.findViewById(R.id.machine_reason);
        }
    }
}
