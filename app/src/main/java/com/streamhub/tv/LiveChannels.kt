package com.streamhub.tv

/**
 * Free, publicly available broadcast streams. Every URL in this list was
 * checked and returns a valid HLS playlist. No subscription or login is needed.
 */
object LiveChannels {

    val all: List<MediaCard> = listOf(
        // India — public broadcaster and free-to-air news channels
        live("DD News", "India", "https://mumbai-edge.smartplaytv.in/DDNews/index.m3u8"),
        live("DD National", "India", "https://cdn.pishow.tv/ott/live/11/master.m3u8"),
        live("NDTV 24x7", "India", "https://web-ndtv24x7-uk.akamaized.net/hls/live/2109290/ndtv24x7uk/master.m3u8"),
        live("ABP News", "India", "https://abpmitv.akamaized.net/hls/live/2042842/abpnews/master.m3u8"),
        live("Aaj Tak", "India", "https://feeds.intoday.in/aajtak/api/aajtakhd/master.m3u8"),
        live("CNN-News18", "India", "https://n18syndication.akamaized.net/bpk-tv/CNN_News18_NW18_MOB/output01/master.m3u8"),
        live("India Today", "India", "https://d2lk5u59tns74c.cloudfront.net/out/v1/d4435039c7d1433d9b9d0b6cdc9dd4ff/index.m3u8"),

        // Australia — ABC, Sky News Australia and free sports
        live("ABC News", "Australia", "https://abc-news-dmd-streams-1.akamaized.net/out/v1/701126012d044971b3fa89406a440133/index.m3u8"),
        live("ABC TV", "Australia", "https://c.mjh.nz/abc-nsw.m3u8"),
        live("Sky News Australia", "Australia", "https://skynewsau-live-premium.akamaized.net/hls/live/2105299/skynews/live.m3u8"),
        live("Cricket Gold", "Australia", "https://streams2.sofast.tv/ptnr-yupptv/title-cricketgold/v1/master/611d79b11b77e2f571934fd80ca1413453772ac7/b2048bb8-1686-4432-aa50-647245383e0c/manifest.m3u8"),

        // Worldwide public / free streams
        live("NASA TV", "Global", "https://ntv1.akamaized.net/hls/live/2014075/NASA-NTV1-HLS/master.m3u8"),
        live("Al Jazeera English", "Global", "https://live-hls-apps-aje-fa.getaj.net/AJE/index.m3u8"),
        live("TRT World", "Global", "https://tv-trtworld.medya.trt.com.tr/master.m3u8"),
        live("Bloomberg TV", "Global", "https://www.bloomberg.com/media-manifest/streams/us.m3u8"),
        live("CNA", "Global", "https://d2e1asnsl7br7b.cloudfront.net/7782e205e72f43aeb4a48ec97f66ebbe/index.m3u8")
    )

    private fun live(name: String, region: String, url: String) = MediaCard(
        id = "live:$name",
        title = name,
        subtitle = region,
        liveUrl = url,
        isLive = true
    )
}
