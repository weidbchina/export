package com.example.exporter.repository;

import com.example.exporter.model.TaskHistoryRecord;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

@Repository
public class TaskHistoryRepository {
    private final LinkedList<TaskHistoryRecord> records = new LinkedList<TaskHistoryRecord>();

    public synchronized void add(TaskHistoryRecord record) {
        records.addFirst(record);
        while (records.size() > 10) {
            records.removeLast();
        }
    }

    public synchronized List<TaskHistoryRecord> latest() {
        return new ArrayList<TaskHistoryRecord>(records);
    }
}
