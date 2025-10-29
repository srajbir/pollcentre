package com.pollcentre;

import java.util.ArrayList;
import java.util.List;

public class Poll {
    public int poll_id;
    public String title;
    public String description;
    public String status;
    public String start_time;
    public String end_time;
    public List<String> options = new ArrayList<>();
}
