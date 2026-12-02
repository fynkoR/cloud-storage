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

    public static String getPathWithoutPrefixUser(String path){
        int indexOfPrefixUser = path.indexOf('/');
        return path.substring(indexOfPrefixUser + 1);
    }

    public static String getDirectoryPathByName(String path, String nameDirectory){
        int indexOfNameDirectory = path.indexOf(nameDirectory);
        return path.substring(0, indexOfNameDirectory + nameDirectory.length() + 1);
    }

    public static String getNameDirectory(String path){
        String pathToDirectory = getPathToResource(path);
        return getNameResource(pathToDirectory);
    }
}
