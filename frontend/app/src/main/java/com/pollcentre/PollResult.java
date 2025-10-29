package com.pollcentre;

import java.util.ArrayList;
import java.util.List;

public class PollResult {
    public int pollId;
    public String title;
    public String description;
    public String status;
    public String startTime;
    public String endTime;
    public boolean hasVoted;
    public List<OptionResult> options = new ArrayList<>();
}
