package top.itlaozai.tirafoime;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * 用户词典管理：查看、搜索、添加、删除、导出（到剪贴板）、导入（从剪贴板）。
 */
public class UserDictActivity extends Activity {

    private UserDict userDict;
    private GlyphTable glyphs;
    private android.graphics.Typeface face;

    private EditText etQuery;
    private ListView list;
    private TextView tvEmpty;

    private final List<UserDict.Row> rows = new ArrayList<UserDict.Row>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle("用户词典");
        userDict = new UserDict(this);
        glyphs = GlyphTable.get(this);
        face = FontStore.get(this);

        setContentView(R.layout.activity_user_dict);

        etQuery = (EditText) findViewById(R.id.etQuery);
        list = (ListView) findViewById(R.id.list);
        tvEmpty = (TextView) findViewById(R.id.tvEmpty);

        list.setAdapter(new BaseAdapter() {
            @Override
            public int getCount() {
                return rows.size();
            }

            @Override
            public Object getItem(int position) {
                return rows.get(position);
            }

            @Override
            public long getItemId(int position) {
                return rows.get(position).id;
            }

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                UserDict.Row r = rows.get(position);
                TextView tv = new TextView(UserDictActivity.this);
                tv.setTextSize(17f);
                tv.setTextColor(0xFF15171C);
                int ph = (int) Ui.dp(UserDictActivity.this, 6);
                int pv = (int) Ui.dp(UserDictActivity.this, 11);
                tv.setPadding(ph, pv, ph, pv);
                tv.setText(r.word + "    ×" + r.freq);
                if (face != null) tv.setTypeface(face);
                return tv;
            }
        });

        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                UserDict.Row r = rows.get(position);
                copy(r.word);
                Toast.makeText(UserDictActivity.this, "已复制：" + r.word, Toast.LENGTH_SHORT).show();
            }
        });

        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                confirmDelete(rows.get(position));
                return true;
            }
        });

        ((Button) findViewById(R.id.btnAdd)).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String w = etQuery.getText().toString().trim();
                if (w.length() == 0) {
                    Toast.makeText(UserDictActivity.this, "先写一个词", Toast.LENGTH_SHORT).show();
                    return;
                }
                userDict.add(w);
                etQuery.setText("");
                reload();
            }
        });

        ((Button) findViewById(R.id.btnExport)).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                doExport();
            }
        });

        ((Button) findViewById(R.id.btnImport)).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                doImport();
            }
        });

        ((Button) findViewById(R.id.btnClear)).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new AlertDialog.Builder(UserDictActivity.this)
                        .setTitle("清空用户词典？")
                        .setMessage("共 " + userDict.count() + " 条，清掉就找不回来了（先导出备份更稳）。")
                        .setNegativeButton("取消", null)
                        .setPositiveButton("清空", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                userDict.clear();
                                reload();
                            }
                        })
                        .show();
            }
        });

        etQuery.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                reload();
            }
        });

        reload();
    }

    private void reload() {
        rows.clear();
        rows.addAll(userDict.rows(etQuery.getText().toString()));
        if (list.getAdapter() != null) ((BaseAdapter) list.getAdapter()).notifyDataSetChanged();
        tvEmpty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
        setTitle("用户词典 · " + userDict.count() + " 条");
    }

    private void confirmDelete(final UserDict.Row r) {
        new AlertDialog.Builder(this)
                .setTitle("删除这个词？")
                .setMessage(r.word + "（用过 " + r.freq + " 次）")
                .setNegativeButton("取消", null)
                .setPositiveButton("删除", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        userDict.remove(r.id);
                        reload();
                    }
                })
                .show();
    }

    private void doExport() {
        final String json = userDict.exportJson();
        copy(json);
        new AlertDialog.Builder(this)
                .setTitle("已复制到剪贴板")
                .setMessage(json.length() > 800 ? json.substring(0, 800) + "\n…（共 "
                        + json.length() + " 字符，已全部复制）" : json)
                .setPositiveButton("好", null)
                .show();
    }

    private void doImport() {
        CharSequence text = null;
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip() != null
                    && cm.getPrimaryClip().getItemCount() > 0) {
                text = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
            }
        } catch (Throwable ignored) {
        }
        if (text == null || text.toString().trim().length() == 0) {
            Toast.makeText(this, "剪贴板是空的：先复制导出内容", Toast.LENGTH_LONG).show();
            return;
        }
        int n = 0;
        try {
            JSONObject root = new JSONObject(text.toString().trim());
            JSONArray arr = root.optJSONArray("entries");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    Object o = arr.opt(i);
                    String w = null;
                    if (o instanceof JSONObject) {
                        w = ((JSONObject) o).optString("word", "");
                    } else if (o != null) {
                        w = String.valueOf(o);
                    }
                    if (w != null && w.trim().length() > 0) {
                        userDict.add(w.trim());
                        n++;
                    }
                }
            }
        } catch (Throwable t) {
            Toast.makeText(this, "解析失败：" + t.getClass().getSimpleName(), Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, "导入 " + n + " 条", Toast.LENGTH_SHORT).show();
        reload();
    }

    private void copy(String s) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("tirafo", s));
        } catch (Throwable ignored) {
        }
    }
}
