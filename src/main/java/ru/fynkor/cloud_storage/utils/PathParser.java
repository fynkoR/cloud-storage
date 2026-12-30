package ru.fynkor.cloud_storage.utils;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class PathParser {

    public static String getPathToResource(String path) {
        Path getPath = Paths.get(path);
        if (getPath.getParent() == null) {
            return "/";
        }
        return normalizePathToDirectory(getPath.getParent().toString());
    }

    public static String normalizePathToDirectory(String getPath) {
        getPath += "/";
        return getPath.replace("\\", "/");
    }

    public static String getZipNameDirectory(String path) {
        return getNameResource(path) + ".zip";
    }

    public static String getNameResource(String path) {
        Path getPath = Paths.get(path);
        return getPath.getFileName().toString();
    }

    public static String getPathStartWithNameDirectory(String path, String nameDirectory) {
        int indexOfNameDirectory = path.indexOf(nameDirectory);
        int indexAfterNameDirectoryAndSlash = indexOfNameDirectory + nameDirectory.length() + 1;
        return path.substring(indexAfterNameDirectoryAndSlash);
    }

    public static String getPathWithoutPrefixUser(String path) {
        int indexOfPrefixUser = path.indexOf('/');
        return path.substring(indexOfPrefixUser + 1);
    }

    public static String getNameDirectory(String path) {
        Path getPath = Paths.get(path);
        if (getPath.getParent() == null) {
            return getPath.getFileName().toString();
        }
        String pathToDirectory = getPathToResource(path);
        return getNameResource(pathToDirectory);
    }

    public static String getNewPathRelativeRenamed(String fromPath, String toPath, String resourcePath) {
        return toPath + resourcePath.replace(fromPath, "");
    }

    public static List<String> getPathsByQuery(List<String> paths, String query) {
        Set<String> results = new HashSet<>();

        for (String pathFromList : paths) {
            if (pathFromList.isEmpty()) {
                continue;
            }

            if (getNameResource(pathFromList.toLowerCase()).contains(query.toLowerCase())) {
                results.add(pathFromList);
            }
            if (pathFromList.contains("/") && getNameDirectory(pathFromList.toLowerCase()).contains(query.toLowerCase())) {
                results.add(getNameDirectory(pathFromList) + "/");
            }
        }

        return results.stream().toList();
    }

    public static List<String> getParentDirectories(String path) {
        List<String> parts = List.of(path.split("/"));
        parts = parts.subList(0, parts.size() - 1);

        List<String> results = new ArrayList<>();
        for (int i = 0; i < parts.size(); i++) {
            if (!results.isEmpty()) {
                results.add(results.get(i - 1) + "/" + parts.get(i));
            } else {
                results.add(parts.get(i));
            }
        }
        return results;
    }
}
