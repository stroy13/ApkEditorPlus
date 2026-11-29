package com.gmail.heagoo.apkeditor;

import android.app.Dialog;
import android.os.AsyncTask;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.ContextMenu;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.TextView;
import com.gmail.heagoo.apkeditor.ac.EditTextWithTip;
import com.gmail.heagoo.apkeditor.base.R;
import com.gmail.heagoo.neweditor.ParserRule;
import java.io.File;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

public class SearchFilenameDialog extends Dialog implements View.OnClickListener, ResSelectionChangeListener, AdapterView.OnItemClickListener, AdapterView.OnItemLongClickListener {
    WeakReference<ApkInfoActivity> activityRef;
    private boolean caseSensitive;
    private EditTextWithTip etSearch;
    private AsyncFolderSearchTask folderSearchTask;
    private int searchGeneration;
    private boolean initializingSearchInput;
    private Button closeBtn;
    private Button deleteBtn;
    private View doneMenu;
    private List<String> filenameList;
    private String keyword;
    private MatchedFilenameAdapter listAdapter;
    private ListView listView;
    private ArrayList<String> matchedFiles;
    private final Set<String> modifiedFiles;
    private String searchFolder;
    private LinearLayout searchingLayout;
    private View selectMenu;
    private View selectionHeaderView;
    private TextView selectionTipTv;
    private TextView titleTv;

    public SearchFilenameDialog(ApkInfoActivity apkInfoActivity, String searchFolder, List<String> filenameList, String keyword, boolean caseSensitive) {
        super(apkInfoActivity);
        this.modifiedFiles = new HashSet();
        this.matchedFiles = new ArrayList<>();
        requestWindowFeature(1);
        if (GlobalConfig.instance(apkInfoActivity).isFullScreen()) {
            getWindow().setFlags(ParserRule.NO_WORD_BREAK, ParserRule.NO_WORD_BREAK);
        }
        this.activityRef = new WeakReference<>(apkInfoActivity);
        this.searchFolder = searchFolder;
        this.filenameList = filenameList;
        this.keyword = keyword;
        this.caseSensitive = caseSensitive;
        if (!this.searchFolder.endsWith("/")) {
            String str = searchFolder + "/";
        }
        init(apkInfoActivity);
    }

    private void init(ApkInfoActivity apkInfoActivity) {
        int resId = R.layout.dlg_filename_searchret;
        View view = LayoutInflater.from(apkInfoActivity).inflate(resId, (ViewGroup) null);
        this.titleTv = (TextView) view.findViewById(R.id.title);
        this.etSearch = view.findViewById(R.id.et_search);
        this.selectionHeaderView = view.findViewById(R.id.res_header_selection);
        this.selectionTipTv = (TextView) view.findViewById(R.id.selection_tip);
        this.listView = (ListView) view.findViewById(R.id.file_list);
        this.searchingLayout = (LinearLayout) view.findViewById(R.id.searching_layout);
        this.doneMenu = view.findViewById(R.id.menu_done);
        this.selectMenu = view.findViewById(R.id.menu_select);
        this.doneMenu.setOnClickListener(this);
        this.selectMenu.setOnClickListener(this);
        this.closeBtn = (Button) view.findViewById(R.id.btn_close);
        this.deleteBtn = (Button) view.findViewById(R.id.btn_delete);
        this.closeBtn.setOnClickListener(this);
        this.deleteBtn.setOnClickListener(this);
        this.initializingSearchInput = true;
        this.etSearch.setText(this.keyword);
        this.etSearch.setSelection(this.etSearch.length());
        this.etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (!SearchFilenameDialog.this.initializingSearchInput) {
                    SearchFilenameDialog.this.startFolderSearch(s.toString().trim());
                }
            }
        });
        this.initializingSearchInput = false;
        this.listView.setVisibility(4);
        setContentView(view);
        startFolderSearch(this.keyword);
    }

    public boolean matchesSearch(String folder, List<String> files, boolean sensitive) {
        return this.caseSensitive == sensitive
                && this.searchFolder.equals(folder)
                && this.filenameList.equals(files);
    }

    public void updateKeyword(String newKeyword) {
        if (newKeyword == null) {
            newKeyword = "";
        }
        if (this.etSearch != null && !newKeyword.equals(this.etSearch.getText().toString())) {
            this.etSearch.setText(newKeyword);
            this.etSearch.setSelection(this.etSearch.length());
        } else {
            startFolderSearch(newKeyword);
        }
    }

    @Override
    public void dismiss() {
        this.searchGeneration++;
        if (this.folderSearchTask != null) {
            this.folderSearchTask.cancel(true);
        }
        super.dismiss();
    }

    private void startFolderSearch(String newKeyword) {
        this.keyword = newKeyword;
        int generation = ++this.searchGeneration;
        if (this.folderSearchTask != null) {
            this.folderSearchTask.cancel(true);
        }
        this.matchedFiles.clear();
        this.listView.setVisibility(4);
        this.searchingLayout.setVisibility(0);
        if (newKeyword.isEmpty()) {
            showMatchedFiles();
            return;
        }
        this.folderSearchTask = new AsyncFolderSearchTask(
                this.searchFolder, this.filenameList, newKeyword, generation);
        this.folderSearchTask.executeOnExecutor(AsyncTask.SERIAL_EXECUTOR, new Object[0]);
    }

    public void showMatchedFiles() {
        String format = this.activityRef.get().getString(R.string.str_files_found);
        String text = String.format(format, Integer.valueOf(this.matchedFiles.size()), this.keyword);
        this.titleTv.setText(text);
        this.listAdapter = new MatchedFilenameAdapter(this.activityRef.get(), this, this.searchFolder, this.matchedFiles);
        this.listView.setAdapter((ListAdapter) this.listAdapter);
        this.listView.setOnItemClickListener(this);
        this.listView.setOnItemLongClickListener(this);
        this.listView.setVisibility(0);
        this.searchingLayout.setVisibility(4);
    }

    @Override
    public void onClick(View v) {
        int id = v.getId();
        if (id == R.id.btn_close) {
            dismiss();
            return;
        }
        if (id == R.id.btn_delete) {
            deleteSelectedFiles();
            return;
        }
        if (id == R.id.menu_done) {
            this.listAdapter.selectNone();
            showNonSelectView();
        } else if (id == R.id.menu_select) {
            if (this.listAdapter.isAllSelected()) {
                this.listAdapter.selectNone();
                showNonSelectView();
            } else {
                this.listAdapter.selectAll();
            }
        }
    }

    private void deleteSelectedFiles() {
        List<Integer> selected = this.listAdapter.getSeletedItems();
        deleteFilesByIndex(selected);
    }

    private void deleteFilesByIndex(List<Integer> indexes) {
        ResListAdapter resManager = this.activityRef.get().getResListAdapter();
        Iterator<Integer> it = indexes.iterator();
        while (it.hasNext()) {
            int index = it.next().intValue();
            String filepath = this.matchedFiles.get(index);
            int pos = filepath.lastIndexOf(47);
            String dirPath = pos != -1 ? filepath.substring(0, pos) : "";
            String fileName = filepath.substring(pos + 1);
            resManager.deleteFile(dirPath, fileName, false);
        }
        ArrayList<String> fileList = new ArrayList<>();
        for (int i = 0; i < this.matchedFiles.size(); i++) {
            if (!indexes.contains(Integer.valueOf(i))) {
                fileList.add(this.matchedFiles.get(i));
            }
        }
        this.matchedFiles = fileList;
        this.listAdapter.resetFileList(this.matchedFiles, indexes);
        if (this.listAdapter.isNonSelected()) {
            showNonSelectView();
        }
    }

    private void showNonSelectView() {
        this.titleTv.setVisibility(0);
        this.selectionHeaderView.setVisibility(8);
        this.deleteBtn.setVisibility(8);
        String format = this.activityRef.get().getString(R.string.str_files_found);
        String text = String.format(format, Integer.valueOf(this.matchedFiles.size()), this.keyword);
        this.titleTv.setText(text);
    }

    @Override
    public void selectionChanged(Set<Integer> selected) {
        if (selected.isEmpty()) {
            showNonSelectView();
            return;
        }
        String text = String.format(this.activityRef.get().getString(R.string.num_items_selected), Integer.valueOf(selected.size()));
        this.selectionTipTv.setText(text);
        this.titleTv.setVisibility(8);
        this.selectionHeaderView.setVisibility(0);
        this.deleteBtn.setVisibility(0);
    }

    @Override
    public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
        String filepath;
        int pos;
        if (position < this.matchedFiles.size() && (pos = (filepath = this.matchedFiles.get(position)).lastIndexOf("/")) != -1) {
            String directory = filepath.substring(0, pos);
            String fileName = filepath.substring(pos + 1);
            this.activityRef.get().openFile(directory, fileName, false);
        }
    }

    public void deleteItem(int position) {
        List<Integer> indexes = new ArrayList<>();
        indexes.add(Integer.valueOf(position));
        deleteFilesByIndex(indexes);
    }

    public void extractItem(int position) {
        if (position < this.matchedFiles.size()) {
            String filepath = this.matchedFiles.get(position);
            this.activityRef.get().extractFileOrDir(filepath);
        }
    }

    public void replaceItem(int position) {
        if (position < this.matchedFiles.size()) {
            String filepath = this.matchedFiles.get(position);
            this.activityRef.get().replaceFile(filepath, new SomethingChangedListener() {
                @Override
                public void somethingChanged() {
                    SearchFilenameDialog.this.listAdapter.notifyDataSetChanged();
                }
            });
        }
    }

    @Override
    public boolean onItemLongClick(AdapterView<?> parent, View view, final int position, long id) {
        parent.setOnCreateContextMenuListener(new View.OnCreateContextMenuListener() {
            @Override
            public void onCreateContextMenu(ContextMenu menu, View v, ContextMenu.ContextMenuInfo menuInfo) {
                MenuItem item1 = menu.add(0, 1, 0, R.string.delete);
                item1.setOnMenuItemClickListener(new MenuItem.OnMenuItemClickListener() {
                    @Override
                    public boolean onMenuItemClick(MenuItem item) {
                        SearchFilenameDialog.this.deleteItem(position);
                        return true;
                    }
                });
                MenuItem item2 = menu.add(0, 2, 0, R.string.extract);
                item2.setOnMenuItemClickListener(new MenuItem.OnMenuItemClickListener() {
                    @Override
                    public boolean onMenuItemClick(MenuItem item) {
                        SearchFilenameDialog.this.extractItem(position);
                        return true;
                    }
                });
                MenuItem item3 = menu.add(0, 3, 0, R.string.replace);
                MenuItem.OnMenuItemClickListener listener = new MenuItem.OnMenuItemClickListener() {
                    @Override
                    public boolean onMenuItemClick(MenuItem item) {
                        SearchFilenameDialog.this.replaceItem(position);
                        return true;
                    }
                };
                item3.setOnMenuItemClickListener(listener);
            }
        });
        return false;
    }

    private class AsyncFolderSearchTask extends AsyncTask<Object, Void, List<String>> {
        private String baseFolder;
        private List<String> filenameList;
        private String keyword;
        private String lowerCaseKeyword;
        private int generation;
        private ArrayList<String> matches = new ArrayList<>();

        public AsyncFolderSearchTask(String folderPath, List<String> filenameList, String keyword,
                int generation) {
            this.baseFolder = folderPath;
            this.filenameList = filenameList;
            this.keyword = keyword;
            this.lowerCaseKeyword = keyword.toLowerCase();
            this.generation = generation;
        }

        private boolean fileMatches(String filename) {
            if (SearchFilenameDialog.this.caseSensitive) {
                boolean bContain = filename.contains(this.keyword);
                return bContain;
            }
            boolean bContain2 = filename.toLowerCase().contains(this.lowerCaseKeyword);
            return bContain2;
        }

        private void searchFolder(File folderFile) {
            if (isCancelled()) {
                return;
            }
            File[] files = folderFile.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (isCancelled()) {
                        return;
                    }
                    if (f.isDirectory()) {
                        searchFolder(f);
                    } else if (fileMatches(f.getName())) {
                        this.matches.add(f.getPath());
                    }
                }
            }
        }

        @Override
        public List<String> doInBackground(Object... params) {
            File root = new File(this.baseFolder);
            for (String filename : this.filenameList) {
                if (isCancelled()) {
                    return this.matches;
                }
                File f = new File(root, filename);
                if (f.exists()) {
                    if (f.isDirectory()) {
                        searchFolder(f);
                    } else if (fileMatches(filename)) {
                        this.matches.add(f.getPath());
                    }
                }
            }
            return this.matches;
        }

        @Override
        public void onPostExecute(List<String> result) {
            if (isCancelled() || this.generation != SearchFilenameDialog.this.searchGeneration) {
                return;
            }
            SearchFilenameDialog.this.matchedFiles.clear();
            SearchFilenameDialog.this.matchedFiles.addAll(result);
            SearchFilenameDialog.this.showMatchedFiles();
        }
    }
}
