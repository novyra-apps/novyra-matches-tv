package com.novyra.tv.data;

import com.novyra.tv.model.Match;
import com.novyra.tv.model.MatchStream;

/**
 * Extension point for real broadcast sources, to be wired in AFTER sources are
 * agreed with the user. Only permission-clean, official sources will be added.
 * No implementation ships yet by design.
 */
public interface StreamSourceProvider {
    /** Returns null when no verified stream is available for the match. */
    MatchStream streamFor(Match match);
}
