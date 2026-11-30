package com.novyra.tv.data;

import com.novyra.tv.model.Match;
import java.util.List;

public interface MatchRepository {
    /** All matches, kickoff-ascending. */
    List<Match> matches();
    Match byId(String id);
}
