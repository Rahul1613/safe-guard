package com.safeguard.app.data.local.db.dao;

import android.database.Cursor;
import android.os.CancellationSignal;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.CoroutinesRoom;
import androidx.room.EntityDeletionOrUpdateAdapter;
import androidx.room.EntityInsertionAdapter;
import androidx.room.RoomDatabase;
import androidx.room.RoomSQLiteQuery;
import androidx.room.util.CursorUtil;
import androidx.room.util.DBUtil;
import androidx.sqlite.db.SupportSQLiteStatement;
import com.safeguard.app.data.local.db.entity.AlertSessionEntity;
import java.lang.Class;
import java.lang.Exception;
import java.lang.Long;
import java.lang.Object;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import javax.annotation.processing.Generated;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlinx.coroutines.flow.Flow;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class AlertSessionDao_Impl implements AlertSessionDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<AlertSessionEntity> __insertionAdapterOfAlertSessionEntity;

  private final EntityDeletionOrUpdateAdapter<AlertSessionEntity> __updateAdapterOfAlertSessionEntity;

  public AlertSessionDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfAlertSessionEntity = new EntityInsertionAdapter<AlertSessionEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `alert_sessions` (`id`,`level`,`startedAt`,`endedAt`,`trackingToken`,`cancelledBy`) VALUES (nullif(?, 0),?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final AlertSessionEntity entity) {
        statement.bindLong(1, entity.getId());
        statement.bindString(2, entity.getLevel());
        statement.bindLong(3, entity.getStartedAt());
        if (entity.getEndedAt() == null) {
          statement.bindNull(4);
        } else {
          statement.bindLong(4, entity.getEndedAt());
        }
        statement.bindString(5, entity.getTrackingToken());
        statement.bindString(6, entity.getCancelledBy());
      }
    };
    this.__updateAdapterOfAlertSessionEntity = new EntityDeletionOrUpdateAdapter<AlertSessionEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "UPDATE OR ABORT `alert_sessions` SET `id` = ?,`level` = ?,`startedAt` = ?,`endedAt` = ?,`trackingToken` = ?,`cancelledBy` = ? WHERE `id` = ?";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final AlertSessionEntity entity) {
        statement.bindLong(1, entity.getId());
        statement.bindString(2, entity.getLevel());
        statement.bindLong(3, entity.getStartedAt());
        if (entity.getEndedAt() == null) {
          statement.bindNull(4);
        } else {
          statement.bindLong(4, entity.getEndedAt());
        }
        statement.bindString(5, entity.getTrackingToken());
        statement.bindString(6, entity.getCancelledBy());
        statement.bindLong(7, entity.getId());
      }
    };
  }

  @Override
  public Object insertSession(final AlertSessionEntity session,
      final Continuation<? super Long> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Long>() {
      @Override
      @NonNull
      public Long call() throws Exception {
        __db.beginTransaction();
        try {
          final Long _result = __insertionAdapterOfAlertSessionEntity.insertAndReturnId(session);
          __db.setTransactionSuccessful();
          return _result;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object updateSession(final AlertSessionEntity session,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __updateAdapterOfAlertSessionEntity.handle(session);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<AlertSessionEntity>> getAllSessionsFlow() {
    final String _sql = "SELECT * FROM alert_sessions ORDER BY startedAt DESC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"alert_sessions"}, new Callable<List<AlertSessionEntity>>() {
      @Override
      @NonNull
      public List<AlertSessionEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfLevel = CursorUtil.getColumnIndexOrThrow(_cursor, "level");
          final int _cursorIndexOfStartedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "startedAt");
          final int _cursorIndexOfEndedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "endedAt");
          final int _cursorIndexOfTrackingToken = CursorUtil.getColumnIndexOrThrow(_cursor, "trackingToken");
          final int _cursorIndexOfCancelledBy = CursorUtil.getColumnIndexOrThrow(_cursor, "cancelledBy");
          final List<AlertSessionEntity> _result = new ArrayList<AlertSessionEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final AlertSessionEntity _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final String _tmpLevel;
            _tmpLevel = _cursor.getString(_cursorIndexOfLevel);
            final long _tmpStartedAt;
            _tmpStartedAt = _cursor.getLong(_cursorIndexOfStartedAt);
            final Long _tmpEndedAt;
            if (_cursor.isNull(_cursorIndexOfEndedAt)) {
              _tmpEndedAt = null;
            } else {
              _tmpEndedAt = _cursor.getLong(_cursorIndexOfEndedAt);
            }
            final String _tmpTrackingToken;
            _tmpTrackingToken = _cursor.getString(_cursorIndexOfTrackingToken);
            final String _tmpCancelledBy;
            _tmpCancelledBy = _cursor.getString(_cursorIndexOfCancelledBy);
            _item = new AlertSessionEntity(_tmpId,_tmpLevel,_tmpStartedAt,_tmpEndedAt,_tmpTrackingToken,_tmpCancelledBy);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Object getActiveSession(final Continuation<? super AlertSessionEntity> $completion) {
    final String _sql = "SELECT * FROM alert_sessions WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<AlertSessionEntity>() {
      @Override
      @Nullable
      public AlertSessionEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfLevel = CursorUtil.getColumnIndexOrThrow(_cursor, "level");
          final int _cursorIndexOfStartedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "startedAt");
          final int _cursorIndexOfEndedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "endedAt");
          final int _cursorIndexOfTrackingToken = CursorUtil.getColumnIndexOrThrow(_cursor, "trackingToken");
          final int _cursorIndexOfCancelledBy = CursorUtil.getColumnIndexOrThrow(_cursor, "cancelledBy");
          final AlertSessionEntity _result;
          if (_cursor.moveToFirst()) {
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final String _tmpLevel;
            _tmpLevel = _cursor.getString(_cursorIndexOfLevel);
            final long _tmpStartedAt;
            _tmpStartedAt = _cursor.getLong(_cursorIndexOfStartedAt);
            final Long _tmpEndedAt;
            if (_cursor.isNull(_cursorIndexOfEndedAt)) {
              _tmpEndedAt = null;
            } else {
              _tmpEndedAt = _cursor.getLong(_cursorIndexOfEndedAt);
            }
            final String _tmpTrackingToken;
            _tmpTrackingToken = _cursor.getString(_cursorIndexOfTrackingToken);
            final String _tmpCancelledBy;
            _tmpCancelledBy = _cursor.getString(_cursorIndexOfCancelledBy);
            _result = new AlertSessionEntity(_tmpId,_tmpLevel,_tmpStartedAt,_tmpEndedAt,_tmpTrackingToken,_tmpCancelledBy);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Object getSessionById(final long id,
      final Continuation<? super AlertSessionEntity> $completion) {
    final String _sql = "SELECT * FROM alert_sessions WHERE id = ? LIMIT 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, id);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<AlertSessionEntity>() {
      @Override
      @Nullable
      public AlertSessionEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfLevel = CursorUtil.getColumnIndexOrThrow(_cursor, "level");
          final int _cursorIndexOfStartedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "startedAt");
          final int _cursorIndexOfEndedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "endedAt");
          final int _cursorIndexOfTrackingToken = CursorUtil.getColumnIndexOrThrow(_cursor, "trackingToken");
          final int _cursorIndexOfCancelledBy = CursorUtil.getColumnIndexOrThrow(_cursor, "cancelledBy");
          final AlertSessionEntity _result;
          if (_cursor.moveToFirst()) {
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final String _tmpLevel;
            _tmpLevel = _cursor.getString(_cursorIndexOfLevel);
            final long _tmpStartedAt;
            _tmpStartedAt = _cursor.getLong(_cursorIndexOfStartedAt);
            final Long _tmpEndedAt;
            if (_cursor.isNull(_cursorIndexOfEndedAt)) {
              _tmpEndedAt = null;
            } else {
              _tmpEndedAt = _cursor.getLong(_cursorIndexOfEndedAt);
            }
            final String _tmpTrackingToken;
            _tmpTrackingToken = _cursor.getString(_cursorIndexOfTrackingToken);
            final String _tmpCancelledBy;
            _tmpCancelledBy = _cursor.getString(_cursorIndexOfCancelledBy);
            _result = new AlertSessionEntity(_tmpId,_tmpLevel,_tmpStartedAt,_tmpEndedAt,_tmpTrackingToken,_tmpCancelledBy);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }
}
