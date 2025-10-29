package com.pollcentre;

import android.content.Context;
import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.*;

public class OngoingAdapter extends RecyclerView.Adapter<OngoingAdapter.PollViewHolder> {

    private final List<PollResult> polls;
    private final VoteListener voteListener;

    public interface VoteListener {
        void onVoteConfirmed(int pollId, int optionId);
    }

    public OngoingAdapter(List<PollResult> polls, VoteListener listener) {
        this.polls = polls;
        this.voteListener = listener;
    }

    @NonNull
    @Override
    public PollViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_ongoing_poll, parent, false);
        return new PollViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull PollViewHolder holder, int position) {
        PollResult poll = polls.get(position);

        holder.tvTitle.setText(poll.title);
        holder.tvDescription.setText(poll.description);
        holder.radioGroup.removeAllViews();

        Context context = holder.itemView.getContext();

        // Add options as RadioButtons dynamically
        for (OptionResult opt : poll.options) {
            RadioButton rb = new RadioButton(context);
            rb.setText(opt.optionText);
            rb.setTextSize(15);
            rb.setPadding(8, 4, 8, 4);
            rb.setTag(opt.optionId);
            holder.radioGroup.addView(rb);
        }

        // If already voted, disable everything
        if (poll.hasVoted) {
            holder.btnVote.setEnabled(false);
            holder.btnVote.setText("Voted");
            for (int i = 0; i < holder.radioGroup.getChildCount(); i++) {
                holder.radioGroup.getChildAt(i).setEnabled(false);
            }
        } else {
            holder.btnVote.setEnabled(true);
            holder.btnVote.setText("Vote");

            holder.btnVote.setOnClickListener(v -> {
                int checkedId = holder.radioGroup.getCheckedRadioButtonId();
                if (checkedId == -1) {
                    Toast.makeText(context, "Please select an option first", Toast.LENGTH_SHORT).show();
                    return;
                }

                RadioButton selected = holder.itemView.findViewById(checkedId);
                int optionId = (int) selected.getTag();

                voteListener.onVoteConfirmed(poll.pollId, optionId);
            });
        }
    }

    @Override
    public int getItemCount() {
        return polls.size();
    }

    static class PollViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle, tvDescription;
        RadioGroup radioGroup;
        Button btnVote;

        PollViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tvPollTitle);
            tvDescription = itemView.findViewById(R.id.tvPollDescription);
            radioGroup = itemView.findViewById(R.id.radioGroupOptions);
            btnVote = itemView.findViewById(R.id.btnVote);
        }
    }
}
