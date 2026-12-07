
package com.example.smart_assistant.service;

import com.example.smart_assistant.dto.PageChunk;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class PageChunkingService {

    private static final int CHUNK_SIZE = 500;
    private static final int OVERLAP = 100;

    public List<PageChunk> createChunks(List<String> pages) {

        List<PageChunk> result = new ArrayList<>();

        int chunkIndex = 0;

        for (int pageIndex = 0; pageIndex < pages.size(); pageIndex++) {

            String text = pages.get(pageIndex);

            if (text == null || text.isBlank()) {
                continue;
            }

            int start = 0;

            while (start < text.length()) {

                int end = Math.min(start + CHUNK_SIZE, text.length());

                String chunkText = text.substring(start, end).trim();

                if (!chunkText.isEmpty()) {
                    result.add(new PageChunk(
                            chunkText,
                            pageIndex + 1,
                            chunkIndex++
                    ));
                }

                if (end == text.length()) {
                    break;
                }

                start = end - OVERLAP;
            }
        }

        return result;
    }
}
