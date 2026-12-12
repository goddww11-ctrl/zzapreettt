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
        subtitle = "Обновлённый профиль zapret2 (2.0.0): TLS-фрагментация + multisplit + QUIC TTL-фулинг",
        isRecommended = true,
        desyncMethod = DesyncMethod.FAKE_TLS_SPLIT,
        splitPos = 1,
        tlsRecordSplit = true,
        tlsRecordSplitChunks = 4,
        quicRepeats = 6,
        fakeTtl = 4,
        splitDelayMs = 3,
        useOob = false,
        httpHostCase = true,
        cliFlagsPreview =
          "winws2 --lua-desync=fake:blob=fake_default_tls:tcp_md5 --lua-desync=multisplit:pos=1,sniext+1 --filter-udp=443 --lua-desync=fake:blob=quic_google2:repeats=6",
        sortOrder = 0,
      ),
      StrategyEntity(
        id = "alt14",
        name = "general (ALT14)",
        subtitle = "Новый пресет 2.0.0 для жёстких ТСПУ: многоточечный сплит заголовка и SNI + глубокий QUIC-фейк",
        isRecommended = true,
        desyncMethod = DesyncMethod.DISORDER,
        splitPos = 1,
        tlsRecordSplit = true,
        tlsRecordSplitChunks = 5,
        quicRepeats = 8,
        fakeTtl = 3,
        splitDelayMs = 4,
        useOob = false,
        httpHostCase = true,
        httpHostNoSpace = true,
        cliFlagsPreview =
          "winws2 --lua-desync=multidisorder:pos=1,5,sniext+1,midsld --lua-desync=fake:blob=fake_default_tls --filter-udp=443 --lua-desync=fake:repeats=8",
        sortOrder = 1,
      ),
      StrategyEntity(
        id = "fake_tls_auto_alt4",
        name = "general (FAKE TLS AUTO ALT4)",
        subtitle = "Новый пресет 2.0.0 для мобильных сетей и Wi-Fi: адаптивный TLS fake + двойной сплит ClientHello",
        isRecommended = false,
        desyncMethod = DesyncMethod.FAKE_TLS_SPLIT,
        splitPos = 2,
        tlsRecordSplit = true,
        tlsRecordSplitChunks = 4,
        quicRepeats = 7,
        fakeTtl = 4,
        splitDelayMs = 3,
        useOob = false,
        httpHostCase = true,
        cliFlagsPreview =
          "winws2 --lua-desync=fake:blob=fake_default_tls:ip_autottl=-2,3-20 --lua-desync=multisplit:pos=2,midsld --filter-udp=443 --lua-desync=fake:repeats=7",
        sortOrder = 2,
      ),
      StrategyEntity(
        id = "alt12",
        name = "general (ALT12)",
        subtitle = "Усиленная десинхронизация 2.0.0: 4 TLS-фрагмента и 8 QUIC-фейков с TTL=4",
        desyncMethod = DesyncMethod.FAKE_TLS_SPLIT,
        splitPos = 1,
        tlsRecordSplit = true,
        tlsRecordSplitChunks = 4,
        quicRepeats = 8,
        fakeTtl = 4,
        splitDelayMs = 3,
        useOob = false,
        httpHostCase = true,
        cliFlagsPreview =
          "winws2 --lua-desync=multisplit:pos=1,midsld --lua-desync=fake:repeats=8 --filter-udp=443 --lua-desync=fake:blob=quic_google2",
        sortOrder = 3,
      ),
      StrategyEntity(
        id = "simple_fake_alt2",
        name = "general (SIMPLE FAKE ALT2)",
        subtitle = "Облегчённая стратегия 2.0.0 с минимальной задержкой и стабильным QUIC",
        desyncMethod = DesyncMethod.SPLIT,
        splitPos = 2,
        tlsRecordSplit = true,
        tlsRecordSplitChunks = 2,
        quicRepeats = 4,
        fakeTtl = 5,
        splitDelayMs = 1,
        useOob = false,
        httpHostCase = true,
        cliFlagsPreview =
          "winws2 --lua-desync=fake,split:pos=2 --lua-desync=fake:repeats=4 --filter-udp=443",
        sortOrder = 4,
      ),
      StrategyEntity(
        id = "fake_tls_auto",
        name = "general (FAKE TLS AUTO)",
        subtitle = "Автоматическая нарезка SNI + маскировка ClientHello на базе zapret2",
        desyncMethod = DesyncMethod.MULTISPLIT,
        splitPos = 1,
        tlsRecordSplit = true,
        tlsRecordSplitChunks = 3,
        quicRepeats = 6,
        fakeTtl = 4,
        splitDelayMs = 2,
        useOob = false,
        httpHostCase = true,
        cliFlagsPreview =
          "winws2 --lua-desync=multisplit:seqovl=681:pos=1,sniext+1 --filter-udp=443 --lua-desync=fake",
        sortOrder = 5,
      ),
      StrategyEntity(
        id = "alt_base",
        name = "general (ALT)",
        subtitle = "Классический сбалансированный профиль Flowseal с шаблонами Discord / Media",
        desyncMethod = DesyncMethod.MULTISPLIT,
        splitPos = 2,
        tlsRecordSplit = true,
        tlsRecordSplitChunks = 3,
        quicRepeats = 5,
        fakeTtl = 4,
        splitDelayMs = 2,
        useOob = false,
        httpHostCase = true,
        cliFlagsPreview =
          "winws2 --template=i --lua-desync=multisplit:pos=2 --dpi-desync-hostcase --filter-udp=443,50000-50100",
        sortOrder = 6,
      ),
      StrategyEntity(
        id = "exp_200",
        name = "general (EXP)",
        subtitle = "Экспериментальный профиль 2.0.0: 6 TLS-фрагментов, OOB и 10 QUIC-фейков",
        desyncMethod = DesyncMethod.TLS_REC_ONLY,
        splitPos = 1,
        tlsRecordSplit = true,
        tlsRecordSplitChunks = 6,
        quicRepeats = 10,
        fakeTtl = 3,
        splitDelayMs = 4,
        useOob = true,
        httpHostCase = true,
        httpHostNoSpace = true,
        cliFlagsPreview =
          "winws2 --lua-desync=tlsrec,multisplit:pos=1,sniext,midsld --oob --filter-udp=443 --lua-desync=fake:repeats=10",
        sortOrder = 7,
      ),
    )

  fun defaultFilterRules(): List<FilterRuleEntity> =
    listOf(
      // list-general.txt (v2.0.0)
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

      // list-google.txt (v2.0.0 YouTube WS Mode)
      FilterRuleEntity(category = ListCategory.GOOGLE, pattern = "youtube.com", note = "YouTube Web/App"),
      FilterRuleEntity(category = ListCategory.GOOGLE, pattern = "youtu.be", note = "YouTube Links"),
      FilterRuleEntity(category = ListCategory.GOOGLE, pattern = "googlevideo.com", note = "YouTube Video WS"),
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

      // ipset-all.txt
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
