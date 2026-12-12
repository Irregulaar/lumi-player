package com.lumi.player.data.db

import androidx.room.TypeConverter
import com.lumi.player.data.model.DownloadKind
import com.lumi.player.data.model.DownloadStatus

class Converters {
    @TypeConverter
    fun downloadKindToString(value: DownloadKind): String = value.name

    @TypeConverter
    fun stringToDownloadKind(value: String): DownloadKind = DownloadKind.valueOf(value)

    @TypeConverter
    fun downloadStatusToString(value: DownloadStatus): String = value.name

    @TypeConverter
    fun stringToDownloadStatus(value: String): DownloadStatus = DownloadStatus.valueOf(value)
}
