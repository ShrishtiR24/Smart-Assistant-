
package com.example.smart_assistant.dto;

public class PageChunk {

    private String text;
    private int pageNumber;
    private int chunkIndex;

    public PageChunk(String text, int pageNumber, int chunkIndex) {
        this.text = text;
        this.pageNumber = pageNumber;
        this.chunkIndex = chunkIndex;
    }

    public String getText() {
        return text;
    }

    public int getPageNumber() {
        return pageNumber;
    }

    public int getChunkIndex() {
        return chunkIndex;
    }
}
