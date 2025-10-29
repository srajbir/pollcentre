package com.pollcentre;

import android.content.Context;
import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.*;

public class PollAdapter extends RecyclerView.Adapter<PollAdapter.ViewHolder> {

    private final List<Poll> polls;
    private final List<Poll> fullList;
    private final OnPollActionListener listener;
    private final Context context;

    public interface OnPollActionListener {
        void onEdit(Poll poll);
        void onDelete(Poll poll);
    }

    public PollAdapter(Context context, List<Poll> polls, OnPollActionListener listener) {
        this.context = context;
        this.polls = polls;
        this.fullList = new ArrayList<>(polls);
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_poll, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Poll poll = polls.get(position);
        holder.tvTitle.setText(poll.title);
        holder.tvDescription.setText(poll.description);
        holder.tvStatus.setText("Status: " + poll.status);
        holder.tvStartTime.setText("Start: " + poll.start_time);
        holder.tvEndTime.setText("End: " + poll.end_time);
        holder.tvOptions.setText("Options: " + String.join(", ", poll.options));

        holder.btnEdit.setOnClickListener(v -> listener.onEdit(poll));
        holder.btnDelete.setOnClickListener(v -> listener.onDelete(poll));
    }

    @Override
    public int getItemCount() {
        return polls.size();
    }

    public void filter(String text) {
        polls.clear();
        if (text.isEmpty()) {
            polls.addAll(fullList);
        } else {
            text = text.toLowerCase();
            for (Poll p : fullList) {
                if (p.title.toLowerCase().contains(text)) {
                    polls.add(p);
                }
            }
        }
        notifyDataSetChanged();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle, tvDescription, tvStatus, tvOptions, tvStartTime, tvEndTime;
        Button btnEdit, btnDelete;
        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvDescription = itemView.findViewById(R.id.tvDescription);
            tvStatus = itemView.findViewById(R.id.tvStatus);
            tvOptions = itemView.findViewById(R.id.tvOptions);
            tvStartTime = itemView.findViewById(R.id.tvStartTime);
            tvEndTime = itemView.findViewById(R.id.tvEndTime);
            btnEdit = itemView.findViewById(R.id.btnEdit);
            btnDelete = itemView.findViewById(R.id.btnDelete);
        }
    }
}
