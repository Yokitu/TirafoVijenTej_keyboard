package top.itlaozai.tirafoime;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

/**
 * 设置页：启用输入法、默认模式、手感、词典地址与语言、刷新、用户词典入口。
 */
public class SettingsActivity extends Activity {

    private Prefs prefs;
    private OnlineDict dict;

    private TextView tvStatus;
    private TextView tvDictStatus;
    private EditText etBase;
    private Spinner spinnerMode;

    private CheckBox cbFont;
    private CheckBox cbVibrate;
    private CheckBox cbSound;
    private CheckBox cbLearn;
    private CheckBox cbLangTirafo;
    private CheckBox cbLangEn;
    private CheckBox cbLangZh;

    private boolean binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle("Tirafo 键盘设置");
        prefs = Prefs.of(this);
        dict = new OnlineDict(this);

        setContentView(R.layout.activity_settings);

        tvStatus = (TextView) findViewById(R.id.tvStatus);
        tvDictStatus = (TextView) findViewById(R.id.tvDictStatus);
        etBase = (EditText) findViewById(R.id.etBase);
        spinnerMode = (Spinner) findViewById(R.id.spinnerMode);

        cbFont = (CheckBox) findViewById(R.id.cbFont);
        cbVibrate = (CheckBox) findViewById(R.id.cbVibrate);
        cbSound = (CheckBox) findViewById(R.id.cbSound);
        cbLearn = (CheckBox) findViewById(R.id.cbLearn);
        cbLangTirafo = (CheckBox) findViewById(R.id.cbLangTirafo);
        cbLangEn = (CheckBox) findViewById(R.id.cbLangEn);
        cbLangZh = (CheckBox) findViewById(R.id.cbLangZh);

        bindValues();

        ((Button) findViewById(R.id.btnEnable)).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openImeSettings();
            }
        });

        ((Button) findViewById(R.id.btnPick)).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    InputMethodManager imm = (InputMethodManager)
                            getSystemService(INPUT_METHOD_SERVICE);
                    if (imm != null) imm.showInputMethodPicker();
                } catch (Throwable t) {
                    Toast.makeText(SettingsActivity.this, "打不开输入法列表", Toast.LENGTH_SHORT).show();
                }
            }
        });

        ((Button) findViewById(R.id.btnSaveBase)).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String s = etBase.getText().toString().trim();
                prefs.setDictBase(s);
                etBase.setText(prefs.dictBase());
                Toast.makeText(SettingsActivity.this, "地址已保存，开始刷新", Toast.LENGTH_SHORT).show();
                refreshDict();
            }
        });

        ((Button) findViewById(R.id.btnResetBase)).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.setDictBase(Prefs.DEFAULT_DICT_BASE);
                etBase.setText(Prefs.DEFAULT_DICT_BASE);
                Toast.makeText(SettingsActivity.this, "已恢复默认地址", Toast.LENGTH_SHORT).show();
            }
        });

        ((Button) findViewById(R.id.btnRefresh)).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                refreshDict();
            }
        });

        ((Button) findViewById(R.id.btnUserDict)).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(SettingsActivity.this, UserDictActivity.class));
            }
        });

        setupSpinner();
        setupChecks();

        dict.loadAsync(new Runnable() {
            @Override
            public void run() {
                updateDictStatus();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateStatus();
        updateDictStatus();
    }

    private void bindValues() {
        binding = true;
        etBase.setText(prefs.dictBase());
        cbFont.setChecked(prefs.fontLabels());
        cbVibrate.setChecked(prefs.vibrate());
        cbSound.setChecked(prefs.sound());
        cbLearn.setChecked(prefs.learn());
        cbLangTirafo.setChecked(prefs.langEnabled("tirafo"));
        cbLangEn.setChecked(prefs.langEnabled("en"));
        cbLangZh.setChecked(prefs.langEnabled("zh"));
        binding = false;
    }

    private void setupSpinner() {
        final String[] modes = new String[]{"映射模式（真实字符 a 1 ,）", "私用区模式（U+E0xx）"};
        ArrayAdapter<String> ad = new ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_item, modes);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerMode.setAdapter(ad);

        binding = true;
        spinnerMode.setSelection(prefs.mode() == Prefs.MODE_PUA ? 1 : 0, false);
        binding = false;

        spinnerMode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (binding) return;
                prefs.setMode(position == 1 ? Prefs.MODE_PUA : Prefs.MODE_MAPPING);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    private void setupChecks() {
        cbFont.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (binding) return;
                prefs.setFontLabels(cbFont.isChecked());
            }
        });
        cbVibrate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (binding) return;
                prefs.setVibrate(cbVibrate.isChecked());
            }
        });
        cbSound.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (binding) return;
                prefs.setSound(cbSound.isChecked());
            }
        });
        cbLearn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (binding) return;
                prefs.setLearn(cbLearn.isChecked());
            }
        });

        View.OnClickListener lang = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (binding) return;
                saveLangs();
                Toast.makeText(SettingsActivity.this, "已保存，下次打开键盘生效", Toast.LENGTH_SHORT).show();
            }
        };
        cbLangTirafo.setOnClickListener(lang);
        cbLangEn.setOnClickListener(lang);
        cbLangZh.setOnClickListener(lang);
    }

    private void saveLangs() {
        StringBuilder sb = new StringBuilder();
        if (cbLangTirafo.isChecked()) sb.append("tirafo");
        if (cbLangEn.isChecked()) {
            if (sb.length() > 0) sb.append(',');
            sb.append("en");
        }
        if (cbLangZh.isChecked()) {
            if (sb.length() > 0) sb.append(',');
            sb.append("zh");
        }
        if (sb.length() == 0) sb.append("tirafo");
        prefs.setLangs(sb.toString());
    }

    private void updateStatus() {
        boolean enabled = imeEnabled();
        boolean current = imeSelected();
        String s;
        if (current) {
            s = "正在使用 ✓";
        } else if (enabled) {
            s = "已启用，还没切换过来 —— 点第 ② 步";
        } else {
            s = "还没启用 —— 点第 ① 步，在系统列表里勾选「Tirafo 键盘」";
        }
        tvStatus.setText(s + "\n字形 " + GlyphTable.get(this).size() + " 个 · 包名 " + getPackageName());
    }

    private boolean imeEnabled() {
        try {
            String enabled = Settings.Secure.getString(getContentResolver(),
                    Settings.Secure.ENABLED_INPUT_METHODS);
            String id = getPackageName() + "/" + TirafoIME.class.getName();
            return enabled != null && enabled.contains(id);
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean imeSelected() {
        try {
            String cur = Settings.Secure.getString(getContentResolver(),
                    Settings.Secure.DEFAULT_INPUT_METHOD);
            return cur != null && cur.startsWith(getPackageName() + "/");
        } catch (Throwable t) {
            return false;
        }
    }

    private void updateDictStatus() {
        if (tvDictStatus == null) return;
        String st = dict.status();
        tvDictStatus.setText("词条：" + (st.length() > 0 ? st : "尚未加载")
                + "\n地址：" + prefs.dictBase());
    }

    private void refreshDict() {
        if (tvDictStatus != null) tvDictStatus.setText("正在刷新…");
        dict.refreshAsync(new Runnable() {
            @Override
            public void run() {
                updateDictStatus();
                Toast.makeText(SettingsActivity.this, "词典刷新完成", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void openImeSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
        } catch (Throwable t) {
            try {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            } catch (Throwable t2) {
                Toast.makeText(this, "请到系统设置 → 语言与输入法 里启用", Toast.LENGTH_LONG).show();
            }
        }
    }
}
