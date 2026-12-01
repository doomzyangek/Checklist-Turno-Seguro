package br.com.turnoseguro.app;

import android.app.AlertDialog;
import android.graphics.Typeface;
import android.text.InputFilter;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

final class AdminWorkspace {
    private static final String CODE_PATTERN = "[a-z][a-z0-9-]{0,39}";
    private final MainActivity activity;
    private final LinearLayout panel;
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private int page;
    private AlertDialog dialog;

    AdminWorkspace(MainActivity activity, LinearLayout panel) {
        this.activity = activity;
        this.panel = panel;
    }

    void show() {
        if (panel.getVisibility() != View.VISIBLE) {
            panel.setVisibility(View.VISIBLE);
            dashboard();
        }
    }

    void hide() {
        if (panel.getVisibility() == View.VISIBLE) {
            reset();
            panel.setVisibility(View.GONE);
        }
    }

    private void dashboard() {
        reset();
        View dashboard = activity.getLayoutInflater().inflate(R.layout.admin_dashboard, panel, true);
        dashboard.findViewById(R.id.admin_machines).setOnClickListener(view -> showEquipment(""));
    }

    private void showEquipment(String feedback) {
        reset();
        button("Voltar ao painel").setOnClickListener(view -> dashboard());
        heading("Máquinas e questionários");
        button("Atualizar lista").setOnClickListener(view -> showEquipment(""));
        if (!feedback.isEmpty()) {
            message(feedback);
        }
        TextView loading = message("Carregando o cadastro…");
        int currentPage = page;
        var types = db.collection("tiposMaquina").get(Source.SERVER);
        var machines = db.collection("maquinas").orderBy("nome").get(Source.SERVER);
        var models = db.collection("modelos").get(Source.SERVER);
        Tasks.whenAll(types, machines, models).addOnCompleteListener(task -> {
            if (!isCurrent(currentPage)) {
                return;
            }
            if (!task.isSuccessful()) {
                loading.setText("Não foi possível carregar o cadastro. Atualize a lista e tente novamente.");
                return;
            }
            panel.removeView(loading);
            Map<String, String> catalog = new TreeMap<>();
            for (DocumentSnapshot model : models.getResult()) {
                catalog.put(model.getId(), model.getId());
            }
            for (DocumentSnapshot type : types.getResult()) {
                catalog.put(type.getId(), nameOf(type));
            }
            showEquipmentForms(catalog);
            List<DocumentSnapshot> machineList = machines.getResult().getDocuments();
            showMachineActions(machineList);
            showQuestionnaireActions(models.getResult().getDocuments(), machineList, catalog);
        });
    }

    private void showEquipmentForms(Map<String, String> catalog) {
        heading("Novo tipo de máquina");
        EditText typeName = field("Nome do tipo", 100);
        EditText typeCode = field("Código do tipo (ex.: empilhadeira)", 40);
        TextView typeMessage = message("");
        Button createType = button("Criar tipo");
        createType.setOnClickListener(view -> {
            String name = requiredName(typeName);
            String code = typeCode.getText().toString().trim();
            if (!code.matches(CODE_PATTERN)) {
                typeCode.setError("Use uma letra minúscula no início. Use letras minúsculas, números e hífen.");
                return;
            }
            if (name == null) {
                return;
            }
            var reference = db.collection("tiposMaquina").document(code);
            doEquipmentWrite(createType, typeMessage, db.runTransaction(transaction -> {
                if (transaction.get(reference).exists()) {
                    return false;
                }
                transaction.set(reference, Collections.singletonMap("nome", name));
                return true;
            }), "Tipo cadastrado.", "Já existe um tipo com esse código.");
        });

        heading("Nova máquina");
        if (catalog.isEmpty()) {
            message("Cadastre um tipo para adicionar a primeira máquina.");
            return;
        }
        EditText machineName = field("Nome da máquina", 100);
        TextView typeLabel = message("Tipo da máquina");
        List<String> codes = new ArrayList<>(catalog.keySet());
        List<String> labels = new ArrayList<>();
        for (String code : codes) {
            String name = catalog.get(code);
            labels.add(code.equals(name) ? code : name + " (" + code + ")");
        }
        Spinner types = new Spinner(activity);
        types.setId(View.generateViewId());
        typeLabel.setLabelFor(types.getId());
        ArrayAdapter<String> adapter = new ArrayAdapter<>(activity, android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        types.setAdapter(adapter);
        panel.addView(types, new LinearLayout.LayoutParams(-1, dp(48)));
        TextView machineMessage = message("");
        Button createMachine = button("Cadastrar máquina");
        createMachine.setOnClickListener(view -> {
            String name = requiredName(machineName);
            if (name == null) {
                return;
            }
            String type = codes.get(types.getSelectedItemPosition());
            Map<String, Object> data = new HashMap<>();
            data.put("nome", name);
            data.put("tipo", type);
            Task<Boolean> save = db.collection("maquinas").document()
                    .set(data).continueWith(task -> {
                        if (!task.isSuccessful()) {
                            throw Objects.requireNonNull(task.getException());
                        }
                        return true;
                    });
            doEquipmentWrite(createMachine, machineMessage, save, "Máquina cadastrada.", "");
        });
    }

    private void showMachineActions(List<DocumentSnapshot> machines) {
        heading("Máquinas cadastradas");
        if (machines.isEmpty()) {
            message("Nenhuma máquina cadastrada.");
        }
        for (DocumentSnapshot machine : machines) {
            String type = machine.get("tipo") instanceof String code ? code : "";
            boolean archived = Boolean.TRUE.equals(machine.get("arquivada"));
            String name = nameOf(machine);
            message(name + " · " + type + (archived ? " · Arquivada" : ""));
            Button action = button(archived ? "Restaurar " + name : "Arquivar " + name);
            TextView feedback = message("");
            action.setOnClickListener(view -> confirm(archived ? "Restaurar máquina" : "Arquivar máquina",
                    archived ? "A máquina volta à lista do Operador." : "O histórico de " + name + " será preservado.",
                    archived ? "Restaurar" : "Arquivar", () -> {
                        Task<Boolean> update = db.runTransaction(transaction -> {
                            var current = transaction.get(machine.getReference());
                            if (!current.exists() || archived != Boolean.TRUE.equals(current.get("arquivada"))) {
                                return false;
                            }
                            transaction.update(machine.getReference(), "arquivada", !archived);
                            return true;
                        });
                        doEquipmentWrite(action, feedback, update, archived ? "Máquina restaurada." : "Máquina arquivada.",
                                "O estado da máquina mudou. Atualize a lista.");
                    }));
        }
    }

    private void showQuestionnaireActions(List<DocumentSnapshot> models, List<DocumentSnapshot> machines,
                                          Map<String, String> catalog) {
        heading("Questionários");
        if (models.isEmpty()) {
            message("Nenhum questionário publicado pelo Supervisor.");
        }
        for (DocumentSnapshot model : models) {
            String type = model.getId();
            String name = catalog.getOrDefault(type, type);
            if (Boolean.TRUE.equals(model.get("arquivado"))) {
                message(name + " · Arquivado");
                continue;
            }
            Button archive = button("Arquivar questionário de " + name);
            TextView feedback = message("");
            List<String> affected = new ArrayList<>();
            for (DocumentSnapshot machine : machines) {
                if (type.equals(machine.get("tipo")) && !Boolean.TRUE.equals(machine.get("arquivada"))) {
                    affected.add(nameOf(machine));
                }
            }
            archive.setOnClickListener(view -> confirm("Arquivar questionário",
                    affected.isEmpty() ? "O Supervisor poderá publicar um novo questionário para " + name + "."
                            : "Aguardando novo questionário após arquivar:\n" + String.join("\n", affected),
                    "Arquivar", () -> {
                        Task<Boolean> update = db.runTransaction(transaction -> {
                            var current = transaction.get(model.getReference());
                            if (!current.exists() || !Objects.equals(current.getData(), model.getData())) {
                                return false;
                            }
                            transaction.update(model.getReference(), "arquivado", true,
                                    "atualizadoEm", FieldValue.serverTimestamp());
                            return true;
                        });
                        doEquipmentWrite(archive, feedback, update, "Questionário arquivado.",
                                "O questionário mudou. Atualize a lista.");
                    }));
        }
    }

    private static String nameOf(DocumentSnapshot document) {
        return document.get("nome") instanceof String name ? name : document.getId();
    }

    private void doEquipmentWrite(Button button, TextView feedback, Task<Boolean> write, String success, String conflict) {
        button.setEnabled(false);
        feedback.setVisibility(View.VISIBLE);
        feedback.setText("Salvando…");
        int currentPage = page;
        write.addOnCompleteListener(task -> {
            if (!isCurrent(currentPage)) {
                return;
            }
            if (task.isSuccessful() && Boolean.TRUE.equals(task.getResult())) {
                showEquipment(success);
            } else {
                button.setEnabled(true);
                feedback.setText(task.isSuccessful() ? conflict : "Não foi possível salvar. Confira a conexão e as permissões.");
            }
        });
    }

    private void confirm(String title, String detail, String action, Runnable onConfirm) {
        dialog = new AlertDialog.Builder(activity)
                .setTitle(title).setMessage(detail)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton(action, (window, which) -> onConfirm.run())
                .show();
    }

    private boolean isCurrent(int expected) {
        return page == expected && panel.getVisibility() == View.VISIBLE && !activity.isDestroyed();
    }

    private void reset() {
        page++;
        if (dialog != null) {
            dialog.dismiss();
            dialog = null;
        }
        panel.removeAllViews();
        ScrollView scroll = activity.findViewById(R.id.screen_root);
        scroll.scrollTo(0, 0);
    }

    private Button button(String label) {
        Button button = new Button(activity, null, 0, R.style.Widget_TurnoSeguro_OutlineButton);
        button.setText(label);
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-1, -2);
        layout.topMargin = dp(8);
        panel.addView(button, layout);
        return button;
    }

    private TextView heading(String label) {
        TextView heading = message(label);
        heading.setTextColor(activity.getColor(R.color.text_primary));
        heading.setTextSize(20);
        heading.setTypeface(heading.getTypeface(), Typeface.BOLD);
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            heading.setAccessibilityHeading(true);
        }
        return heading;
    }

    private TextView message(String text) {
        TextView message = new TextView(activity);
        message.setText(text);
        message.setTextColor(activity.getColor(R.color.text_secondary));
        message.setTextSize(14);
        message.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        message.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-1, -2);
        layout.topMargin = dp(8);
        panel.addView(message, layout);
        return message;
    }

    private EditText field(String hint, int maxLength) {
        EditText field = new EditText(activity, null, 0, R.style.Widget_TurnoSeguro_CredentialField);
        field.setHint(hint);
        field.setSingleLine(true);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(maxLength)});
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-1, -2);
        layout.topMargin = dp(8);
        panel.addView(field, layout);
        return field;
    }

    private static String requiredName(EditText field) {
        String name = field.getText().toString().trim();
        if (name.isEmpty()) {
            field.setError("Informe um nome.");
            return null;
        }
        return name;
    }

    private int dp(int value) {
        return Math.round(value * panel.getResources().getDisplayMetrics().density);
    }
}
