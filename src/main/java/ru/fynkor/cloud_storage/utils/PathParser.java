package ru.fynkor.cloud_storage.utils;

import java.nio.file.Path;
import java.nio.file.Paths;

public final class PathParser {

    public static String getPathToResource(String path){
        Path getPath = Paths.get(path);
        if(getPath.getParent() == null){
            return "/";
        }
        return normalizePathToDirectory(getPath.getParent().toString());
    }

    public static String normalizePathToDirectory(String getPath){
        getPath += "/";
        return getPath.replace("\\", "/");
    }

    public static String getZipNameDirectory(String path){
        return getNameResource(path) + ".zip";
    }

    public static String getNameResource(String path){
        Path getPath = Paths.get(path);
        return getPath.getFileName().toString();
    }

    public static String getPathStartWithNameDirectory(String path, String nameDirectory){
        int indexOfNameDirectory = path.indexOf(nameDirectory);
        int indexAfterNameDirectoryAndSlash = indexOfNameDirectory + nameDirectory.length() + 1;
        return path.substring(indexAfterNameDirectoryAndSlash);
    }

    /*public static String getPathResourcesWhichInDirectory(String path){
        int indexOfNameDirectory = path.indexOf(getNameResource(path));
        return path.substring(indexOfNameDirectory);
    }*/
}
