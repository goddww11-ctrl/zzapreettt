package com.example.data

import com.example.model.DesyncMethod
import com.example.model.FilterRuleEntity
import com.example.model.ListCategory
import com.example.model.StrategyEntity

object ZapretDefaults {

  fun defaultStrategies(): List<StrategyEntity> =
    listOf(
      StrategyEntity(
        id = "alt11",
        name = "general (ALT11)",
        subtitle = "Обновлённый профиль 1.10.4: TLS/QUIC фейки, SNI-сплит и стабильный обход Discord + YouTube",
        isRecommended = true,
        desyncMethod = DesyncMethod.FAKE_TLS_SPLIT,
        splitPos = 2,
        tlsRecordSplit = true,
        tlsRecordSplitChunks = 3,
        quicRepeats = 6,
        splitDelayMs = 2,
        useOob = false,
        httpHostCase = true,
        cliFlagsPreview =
          "--filter-tcp=443 --dpi-desync=fake,multisplit --dpi-desync-split-pos=2,sniext+1 --dpi-desync-repeats=6 --filter-udp=443 --dpi-desync=fake --dpi-desync-repeats=6",
        sortOrder = 0,
      ),
      StrategyEntity(
        id = "alt12",
        name = "general (ALT12)",
        subtitle = "Усиленная десинхронизация 1.10.4 для жёсткого ТСПУ: глубокая фрагментация TLS-записей и 8 QUIC-пакетов",
        isRecommended = false,
        desyncMethod = DesyncMethod.FAKE_TLS_SPLIT,
        splitPos = 1,
        tlsRecordSplit = true,
        tlsRecordSplitChunks = 4,
        quicRepeats = 8,
        splitDelayMs = 3,
        useOob = false,
        httpHostCase = true,
        cliFlagsPreview =
          "--filter-tcp=443 --dpi-desync=fake,multisplit --dpi-desync-split-pos=1,midsld --dpi-desync-repeats=8 --filter-udp=443 --dpi-desync=fake --dpi-desync-repeats=8",
        sortOrder = 1,
      ),
      StrategyEntity(
        id = "simple_fake_alt2",
        name = "general (SIMPLE FAKE ALT2)",
        subtitle = "Облегчённая стратегия 1.10.4 с обновлённым TLS/QUIC фейком и минимальной задержкой",
        isRecommended = false,
        desyncMethod = DesyncMethod.SPLIT,
        splitPos = 2,
        tlsRecordSplit = true,
        tlsRecordSplitChunks = 2,
        quicRepeats = 4,
        splitDelayMs = 1,
        useOob = false,
        httpHostCase = true,
        cliFlagsPreview =
          "--filter-tcp=80,443 --dpi-desync=fake,split --dpi-desync-split-pos=2 --dpi-desync-repeats=4 --filter-udp=443 --dpi-desync=fake",
        sortOrder = 2,
      ),
      StrategyEntity(
        id = "fake_tls_auto",
        name = "general (FAKE TLS AUTO)",
        subtitle = "Автоматическая нарезка SNI + маскировка ClientHello для мобильных операторов",
        desyncMethod = DesyncMethod.MULTISPLIT,
        splitPos = 1,
        tlsRecordSplit = true,
        tlsRecordSplitChunks = 3,
        quicRepeats = 6,
        splitDelayMs = 2,
        useOob = false,
        httpHostCase = true,
        cliFlagsPreview =
          "--filter-tcp=443 --dpi-desync=multisplit --dpi-desync-split-seqovl=681 --dpi-desync-split-pos=1,sniext+1 --filter-udp=443 --dpi-desync=fake",
        sortOrder = 3,
      ),
      StrategyEntity(
        id = "alt_base",
        name = "general (ALT)",
        subtitle = "Классический сбалансированный профиль Flowseal с сегментацией TCP и HTTP HostCase",
        desyncMethod = DesyncMethod.MULTISPLIT,
        splitPos = 2,
        tlsRecordSplit = true,
        tlsRecordSplitChunks = 2,
        quicRepeats = 5,
        splitDelayMs = 2,
        useOob = false,
        httpHostCase = true,
        cliFlagsPreview =
          "--filter-tcp=80,443 --dpi-desync=fake,fakedsplit --dpi-desync-split-pos=2 --dpi-desync-fooling=ts --filter-udp=443,50000-50100 --dpi-desync=fake",
        sortOrder = 4,
      ),
      StrategyEntity(
        id = "alt4_oob",
        name = "general (ALT4 / OOB)",
        subtitle = "Использует срочные TCP Urgent (OOB) байты и сплит для обхода строгих DPI",
        desyncMethod = DesyncMethod.OOB,
        splitPos = 2,
        tlsRecordSplit = true,
        tlsRecordSplitChunks = 2,
        quicRepeats = 6,
        splitDelayMs = 2,
        useOob = true,
        httpHostCase = true,
        cliFlagsPreview =
          "--filter-tcp=443 --dpi-desync=fake,oob --dpi-desync-split-pos=2 --dpi-desync-oob-data=0x61 --filter-udp=443 --dpi-desync=fake",
        sortOrder = 5,
      ),
      StrategyEntity(
        id = "alt6_disorder",
        name = "general (ALT6 / Disorder)",
        subtitle = "Изменение порядка сегментов и дробная передача SNI для нестандартных провайдеров",
        desyncMethod = DesyncMethod.DISORDER,
        splitPos = 3,
        tlsRecordSplit = true,
        tlsRecordSplitChunks = 3,
        quicRepeats = 6,
        splitDelayMs = 4,
        useOob = false,
        httpHostCase = true,
        httpHostNoSpace = true,
        cliFlagsPreview =
          "--filter-tcp=80,443 --dpi-desync=fake,disorder2 --dpi-desync-split-pos=3,midsld --dpi-desync-hostcase --filter-udp=443 --dpi-desync=fake",
        sortOrder = 6,
      ),
      StrategyEntity(
        id = "exp_1104",
        name = "general (EXP)",
        subtitle = "Экспериментальный профиль 1.10.4: 5-частная нарезка TLS Record + агрессивный QUIC-фейк",
        desyncMethod = DesyncMethod.TLS_REC_ONLY,
        splitPos = 1,
        tlsRecordSplit = true,
        tlsRecordSplitChunks = 5,
        quicRepeats = 10,
        splitDelayMs = 3,
        useOob = true,
        httpHostCase = true,
        httpHostNoSpace = true,
        cliFlagsPreview =
          "--filter-tcp=443 --dpi-desync=tlsrec,multisplit --dpi-desync-split-pos=1,sniext,midsld --dpi-desync-repeats=10 --filter-udp=443 --dpi-desync=fake",
        sortOrder = 7,
      ),
    )

  fun defaultFilterRules(): List<FilterRuleEntity> =
    listOf(
      // list-general.txt (v1.10.4)
      FilterRuleEntity(category = ListCategory.GENERAL, pattern = "discord.com", note = "Discord Core"),
      FilterRuleEntity(category = ListCategory.GENERAL, pattern = "discord.gg", note = "Discord Invites"),
      FilterRuleEntity(category = ListCategory.GENERAL, pattern = "discordapp.com", note = "Discord Gateway/API"),
      FilterRuleEntity(category = ListCategory.GENERAL, pattern = "discordapp.net", note = "Discord Media"),
      FilterRuleEntity(category = ListCategory.GENERAL, pattern = "discord.media", note = "Discord Voice/RTC"),
      FilterRuleEntity(category = ListCategory.GENERAL, pattern = "discordcdn.com", note = "Discord CDN"),
      FilterRuleEntity(category = ListCategory.GENERAL, pattern = "discord.app", note = "Discord App"),
      FilterRuleEntity(category = ListCategory.GENERAL, pattern = "discordstatus.com", note = "Discord Status"),
      FilterRuleEntity(category = ListCategory.GENERAL, pattern = "discordsays.com", note = "Discord Activities"),
      FilterRuleEntity(category = ListCategory.GENERAL, pattern = "dis.gd", note = "Discord Shortlink"),
      FilterRuleEntity(category = ListCategory.GENERAL, pattern = "cloudflare-ech.com", note = "Cloudflare ECH"),
      FilterRuleEntity(category = ListCategory.GENERAL, pattern = "encryptedsni.com", note = "ECH Test"),
      FilterRuleEntity(category = ListCategory.GENERAL, pattern = "cloudflare-dns.com", note = "DoH Cloudflare"),
      FilterRuleEntity(category = ListCategory.GENERAL, pattern = "dns.google", note = "DoH Google"),
      FilterRuleEntity(category = ListCategory.GENERAL, pattern = "dns.quad9.net", note = "DoH Quad9"),
      FilterRuleEntity(category = ListCategory.GENERAL, pattern = "7tv.app", note = "7TV Emotes"),
      FilterRuleEntity(category = ListCategory.GENERAL, pattern = "betterttv.net", note = "BetterTTV"),
      FilterRuleEntity(category = ListCategory.GENERAL, pattern = "frankerfacez.com", note = "FFZ Addon"),
      FilterRuleEntity(category = ListCategory.GENERAL, pattern = "live-video.net", note = "Streaming CDN"),
      FilterRuleEntity(category = ListCategory.GENERAL, pattern = "cloudfront.net", note = "AWS CloudFront"),

      // list-google.txt (v1.10.4)
      FilterRuleEntity(category = ListCategory.GOOGLE, pattern = "youtube.com", note = "YouTube Web/App"),
      FilterRuleEntity(category = ListCategory.GOOGLE, pattern = "youtu.be", note = "YouTube Links"),
      FilterRuleEntity(category = ListCategory.GOOGLE, pattern = "googlevideo.com", note = "YouTube Video CDN"),
      FilterRuleEntity(category = ListCategory.GOOGLE, pattern = "ytimg.com", note = "YouTube Thumbnails"),
      FilterRuleEntity(category = ListCategory.GOOGLE, pattern = "ggpht.com", note = "YouTube Avatars"),
      FilterRuleEntity(category = ListCategory.GOOGLE, pattern = "youtubei.googleapis.com", note = "YouTube InnerTube API"),
      FilterRuleEntity(category = ListCategory.GOOGLE, pattern = "googleusercontent.com", note = "Google User Content"),
      FilterRuleEntity(category = ListCategory.GOOGLE, pattern = "gstatic.com", note = "Google Static Assets"),

      // list-exclude.txt
      FilterRuleEntity(category = ListCategory.EXCLUDE, pattern = "localhost", note = "Локальный хост"),
      FilterRuleEntity(category = ListCategory.EXCLUDE, pattern = "127.0.0.1", note = "Loopback"),
      FilterRuleEntity(category = ListCategory.EXCLUDE, pattern = "gosuslugi.ru", note = "Госуслуги"),
      FilterRuleEntity(category = ListCategory.EXCLUDE, pattern = "sberbank.ru", note = "Банкинг"),
      FilterRuleEntity(category = ListCategory.EXCLUDE, pattern = "tbank.ru", note = "Банкинг"),
      FilterRuleEntity(category = ListCategory.EXCLUDE, pattern = "vk.com", note = "Локальные сервисы"),
      FilterRuleEntity(category = ListCategory.EXCLUDE, pattern = "yandex.ru", note = "Локальные сервисы"),

      // ipset-all.txt (v1.10.4 refreshed IPSet)
      FilterRuleEntity(category = ListCategory.IPSET_ALL, pattern = "162.159.128.0/17", note = "Discord / Cloudflare"),
      FilterRuleEntity(category = ListCategory.IPSET_ALL, pattern = "104.16.0.0/12", note = "Cloudflare Edge"),
      FilterRuleEntity(category = ListCategory.IPSET_ALL, pattern = "172.64.0.0/13", note = "Cloudflare / Discord"),
      FilterRuleEntity(category = ListCategory.IPSET_ALL, pattern = "173.194.0.0/16", note = "Google / YouTube"),
      FilterRuleEntity(category = ListCategory.IPSET_ALL, pattern = "142.250.0.0/15", note = "Google / YouTube"),
      FilterRuleEntity(category = ListCategory.IPSET_ALL, pattern = "216.58.192.0/19", note = "Google Video"),
      FilterRuleEntity(category = ListCategory.IPSET_ALL, pattern = "66.22.192.0/18", note = "Discord Voice"),

      // ipset-exclude.txt
      FilterRuleEntity(category = ListCategory.IPSET_EXCLUDE, pattern = "10.0.0.0/8", note = "Private LAN"),
      FilterRuleEntity(category = ListCategory.IPSET_EXCLUDE, pattern = "172.16.0.0/12", note = "Private LAN"),
      FilterRuleEntity(category = ListCategory.IPSET_EXCLUDE, pattern = "192.168.0.0/16", note = "Home LAN"),
      FilterRuleEntity(category = ListCategory.IPSET_EXCLUDE, pattern = "127.0.0.0/8", note = "Loopback"),
      FilterRuleEntity(category = ListCategory.IPSET_EXCLUDE, pattern = "100.64.0.0/10", note = "CGNAT"),
    )
}
