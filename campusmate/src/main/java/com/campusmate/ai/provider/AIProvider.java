package com.campusmate.ai.provider;

import com.campusmate.ai.AIMessage;
import com.campusmate.ai.AIProviderException;
import com.campusmate.ai.AIReply;
import com.campusmate.ai.tools.AITool;
import java.util.List;

/**
 * Abstraction over any AI company's API. CampusMate is not tied to one vendor:
 * add a new class that implements this interface to support another provider.
 */
public interface AIProvider {
    String name();

    String model();

    boolean isConfigured();

    AIReply complete(String systemPrompt, List<AIMessage> messages, List<AITool> tools) throws AIProviderException;
}
