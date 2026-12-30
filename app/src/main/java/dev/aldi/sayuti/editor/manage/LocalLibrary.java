package dev.aldi.sayuti.editor.manage;

import static pro.sketchware.utility.FileUtil.formatFileSize;
import static pro.sketchware.utility.FileUtil.getFileSize;

import androidx.annotation.Nullable;

import java.io.File;

public class LocalLibrary {
    private final String name;
    private final String size;
    @Nullable
    private final File directory;
    private boolean isSelected;

    private LocalLibrary(String name, String size, @Nullable File directory) {
        this.name = name;
        this.size = size;
        this.directory = directory;
    }

    public static LocalLibrary fromFile(File file) {
        return new LocalLibrary(file.getName(), formatFileSize(getFileSize(file)), file);
    }

    public String getName() {
        return name;
    }

    public String getSize() {
        return size;
    }

    @Nullable
    public File getDirectory() {
        return directory;
    }

    public boolean isSelected() {
        return isSelected;
    }

    public void setSelected(boolean isSelected) {
        this.isSelected = isSelected;
    }
}
