package com.yutong.flag.logic;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Client-session-only gallery of files chosen by the operator in the native file dialog.
 *
 * <p>This is only a list of file paths: it never copies, uploads or publishes a file.
 * Server gallery ids are content-addressed and live in a different collection, so adding,
 * cycling or removing a local item cannot reorder or mutate the server list.</p>
 */
public final class LocalImageGallery {
    private final Set<Path> paths = new LinkedHashSet<>();
    private Path selected;
    private boolean active;

    /** Stable insertion order, unique by normalized absolute path. */
    public List<Path> paths() {
        return List.copyOf(this.paths);
    }

    public int size() {
        return this.paths.size();
    }

    public boolean isEmpty() {
        return this.paths.isEmpty();
    }

    /** The highlighted local item even while a server preview temporarily hides it. */
    public Path selected() {
        return this.selected;
    }

    /** True only while the local preview, rather than a server image, is displayed. */
    public boolean active() {
        return this.active;
    }

    /**
     * Add a multi-selection in dialog order, skipping duplicates and null entries.
     * The first newly added path becomes selected. Picking only existing paths selects
     * the first picked one without creating a duplicate entry.
     *
     * @return number of newly added unique paths
     */
    public int addAll(List<Path> additions) {
        if (additions == null || additions.isEmpty()) {
            return 0;
        }
        List<Path> normalized = new ArrayList<>();
        for (Path path : additions) {
            if (path != null) {
                normalized.add(path.toAbsolutePath().normalize());
            }
        }
        if (normalized.isEmpty()) {
            return 0;
        }
        Path firstAdded = null;
        int added = 0;
        for (Path path : normalized) {
            if (this.paths.add(path)) {
                added++;
                if (firstAdded == null) {
                    firstAdded = path;
                }
            }
        }
        this.selected = firstAdded == null ? normalized.get(0) : firstAdded;
        this.active = true;
        return added;
    }

    /** Pick an existing thumbnail directly instead of advancing through the list. */
    public boolean select(Path path) {
        if (path == null) {
            return false;
        }
        Path normalized = path.toAbsolutePath().normalize();
        if (!this.paths.contains(normalized)) {
            return false;
        }
        this.selected = normalized;
        this.active = true;
        return true;
    }

    /** Advance to the next stored item (wrapping), activating the local preview. */
    public Path next() {
        if (this.paths.isEmpty()) {
            this.selected = null;
            this.active = false;
            return null;
        }
        List<Path> ordered = new ArrayList<>(this.paths);
        int current = ordered.indexOf(this.selected);
        this.selected = ordered.get((current + 1) % ordered.size());
        this.active = true;
        return this.selected;
    }

    /** Hide the local preview while keeping the selected file and list intact. */
    public void deactivate() {
        this.active = false;
    }

    /** Remove only the highlighted local item, never a server gallery entry. */
    public boolean removeSelected() {
        if (this.selected == null || !this.paths.remove(this.selected)) {
            return false;
        }
        this.selected = null;
        this.active = false;
        return true;
    }

    public void clear() {
        this.paths.clear();
        this.selected = null;
        this.active = false;
    }
}
