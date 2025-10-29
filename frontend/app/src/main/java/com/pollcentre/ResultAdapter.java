package com.pollcentre;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;

public class ResultAdapter extends RecyclerView.Adapter<ResultAdapter.ViewHolder> {

    private List<PollResult> pollList;

    public ResultAdapter(List<PollResult> pollList) {
        this.pollList = pollList;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_poll_result, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        PollResult poll = pollList.get(position);

        holder.tvPollTitle.setText(poll.title);
        holder.tvPollDescription.setText(poll.description);

        // === Format dates (remove time) ===
        String startDate = formatDate(poll.startTime);
        String endDate = formatDate(poll.endTime);
        holder.tvPollDate.setText("Start: " + startDate + " | End: " + endDate);

        // === Calculate total votes ===
        int totalVotes = 0;
        for (OptionResult option : poll.options) {
            totalVotes += option.totalVotes;
        }
        holder.tvTotalVotes.setText(totalVotes + " votes");

        // === Populate options ===
        holder.layoutOptions.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(holder.itemView.getContext());

        for (OptionResult option : poll.options) {
            View optView = inflater.inflate(R.layout.item_poll_option, holder.layoutOptions, false);

            TextView tvOptionText = optView.findViewById(R.id.tvOptionText);
            TextView tvOptionPercentage = optView.findViewById(R.id.tvOptionPercentage);

            tvOptionText.setText(option.optionText);
            tvOptionPercentage.setText(option.totalVotes + " votes");

            holder.layoutOptions.addView(optView);
        }
    }

    @Override
    public int getItemCount() {
        return pollList.size();
    }

    // === Helper method to show only date (yyyy-MM-dd or yyyy-MM-dd HH:mm:ss → dd MMM yyyy) ===
    private String formatDate(String dateTime) {
        if (dateTime == null || dateTime.isEmpty()) return "";
        try {
            String[] parts = dateTime.split(" ");
            String datePart = parts[0];
            SimpleDateFormat inputFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
            SimpleDateFormat outputFormat = new SimpleDateFormat("dd MMM yyyy", Locale.getDefault());
            return outputFormat.format(inputFormat.parse(datePart));
        } catch (Exception e) {
            return dateTime;
        }
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvPollTitle, tvPollDescription, tvPollDate, tvTotalVotes;
        LinearLayout layoutOptions;

        ViewHolder(View itemView) {
            super(itemView);
            tvPollTitle = itemView.findViewById(R.id.tvPollTitle);
            tvPollDescription = itemView.findViewById(R.id.tvPollDescription);
            tvPollDate = itemView.findViewById(R.id.tvPollDate);
            tvTotalVotes = itemView.findViewById(R.id.tvTotalVotes);
            layoutOptions = itemView.findViewById(R.id.layoutOptions);
        }
    }
}
