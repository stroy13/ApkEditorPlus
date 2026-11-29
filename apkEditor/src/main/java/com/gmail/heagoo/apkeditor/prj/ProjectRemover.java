package com.gmail.heagoo.apkeditor.prj;

import android.content.Context;
import android.widget.Toast;

import com.gmail.heagoo.apkeditor.ProcessingDialog;
import com.gmail.heagoo.apkeditor.base.R;
import com.gmail.heagoo.common.FileUtil;
import com.gmail.heagoo.common.SDCard;

import java.io.File;
import java.lang.ref.WeakReference;

// Help to remove a project
class ProjectRemover implements ProcessingDialog.ProcessingInterface {
    private WeakReference<ProjectListActivity> actRef;
    private ProjectListAdapter.ItemInfo itemInfo;
    private boolean result;
    private boolean externalDecodedPreserved;

    ProjectRemover(ProjectListActivity activity, ProjectListAdapter.ItemInfo itemInfo) {
        this.actRef = new WeakReference<>(activity);
        this.itemInfo = itemInfo;
        this.result = false;
    }

    @Override
    public void process() throws Exception {

        String projectFolder = SDCard.makeDir(actRef.get(), ".projects");
        File project = new File(projectFolder, itemInfo.name).getCanonicalFile();
        File decoded = new File(itemInfo.decodeDirectory).getCanonicalFile();
        // Legacy project metadata may point anywhere. Only the project-owned tree
        // is removed; an external decoded directory must never be trusted for deletion.
        externalDecodedPreserved = decoded.exists() && !decoded.toPath().startsWith(project.toPath());
        FileUtil.deleteWithin(new File(projectFolder), itemInfo.name);
        this.result = true;
    }

    @Override
    public void afterProcess() {
        if (this.result) {
            Context ctx = actRef.get();
            Toast.makeText(ctx,
                    String.format(ctx.getString(R.string.project_removed), itemInfo.name),
                    Toast.LENGTH_LONG).show();
            if (externalDecodedPreserved) {
                Toast.makeText(ctx, R.string.project_external_decoded_preserved, Toast.LENGTH_LONG).show();
            }
            actRef.get().updateProjectList();
        }
    }
}
