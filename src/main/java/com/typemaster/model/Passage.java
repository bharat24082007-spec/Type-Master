package com.typemaster.model;

/**
 * Represents a typing passage stored in the database.
 */
public class Passage {
    private long id;
    private String title;
    private String category;
    private String content;
    private int wordCount;
    private int difficultyLevel;

    public Passage() {
    }

    public Passage(long id, String title, String category, String content, int wordCount, int difficultyLevel) {
        this.id = id;
        this.title = title;
        this.category = category;
        this.content = content;
        this.wordCount = wordCount;
        this.difficultyLevel = difficultyLevel;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public int getWordCount() {
        return wordCount;
    }

    public void setWordCount(int wordCount) {
        this.wordCount = wordCount;
    }

    public int getDifficultyLevel() {
        return difficultyLevel;
    }

    public void setDifficultyLevel(int difficultyLevel) {
        this.difficultyLevel = difficultyLevel;
    }

    public String getLengthLabel() {
        int effectiveChars = content != null ? content.trim().length() : wordCount * 5;
        if (effectiveChars <= 145) {
            return "Short";
        }
        if (effectiveChars <= 365) {
            return "Medium";
        }
        return "Long";
    }

    @Override
    public String toString() {
        return title + " [" + getLengthLabel() + " • " + wordCount + "w]";
    }
}
