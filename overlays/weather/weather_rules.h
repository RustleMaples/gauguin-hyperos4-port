/* Generated read-only weather patch tables for MIUIWeather (ARM64). */
#ifndef GAUGUIN_WEATHER_RULES_H
#define GAUGUIN_WEATHER_RULES_H

#include <stdint.h>

#define TARGET_HYPER 1
#define TARGET_APP   2
#define FLAG_HYPER   1
#define FLAG_APP     2
#define FLAG_CITY    4
#define MAX_PAT_LEN  24
#define MAX_PATCHES  4
#define NUM_ANCHORS  4

struct patch_desc {
    uint32_t offset;
    uint32_t kind;
    uint32_t flag_bit;
    uint32_t arg;
};

struct rule_def {
    uint8_t target;
    uint8_t variant;
    uint8_t len;
    uint8_t npatch;
    uint8_t ca_idx[2];
    uint8_t ca_slot[2];
    uint32_t pat[MAX_PAT_LEN];
    uint32_t msk[MAX_PAT_LEN];
    struct patch_desc patches[MAX_PATCHES];
};

struct anchor_def {
    uint8_t len;
    uint32_t pat[MAX_PAT_LEN];
    uint32_t msk[MAX_PAT_LEN];
};

struct sym_patch {
    const char *name;
    uint32_t ins0;
    uint32_t ins1;
};

static const struct anchor_def ANCHORS[NUM_ANCHORS] = {
    { 4, { 0xd28000c0u, 0xf9403f41u, 0xf916ac20u, 0xd2800060u }, { 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffffffffu } },
    { 4, { 0xd28000c0u, 0xf9403f41u, 0xf916b420u, 0xd2800060u }, { 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffffffffu } },
    { 6, { 0xa9bf79fdu, 0xaa0f03fdu, 0x94000000u, 0xf100081fu, 0x54000000u, 0x910082c0u }, { 0xffffffffu, 0xffffffffu, 0xfc000000u, 0xffffffffu, 0xff000010u, 0xffffffffu } },
    { 22, { 0xa9bf79fdu, 0xaa0f03fdu, 0xd10061efu, 0x94000000u, 0xf85ff001u, 0xd34c7c21u, 0xf90001e0u, 0xaa0103e0u, 0xd13fe81eu, 0xf87e7abeu, 0xd63f03c0u, 0xf81f83a0u, 0x91400370u, 0xf9400210u, 0xf90001f0u, 0x94000000u, 0xaa0003e1u, 0xf85f83a0u, 0xf85ff002u, 0xd34c7c42u, 0xa90001e1u, 0xaa0203e0u }, { 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xfc000000u, 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffc003ffu, 0xffc003ffu, 0xffffffffu, 0xfc000000u, 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffffffffu } },
};

static const struct sym_patch DEVICE_SYMS[6] = {
    { "_ZNK11DeviceUtils19isLowDeviceLevelOS1Ev", 0x52800000u, 0xd65f03c0u },
    { "_ZNK11DeviceUtils22isMiddleDeviceLevelOS1Ev", 0x52800000u, 0xd65f03c0u },
    { "_ZNK11DeviceUtils18isMiddleLevelPhoneEv", 0x52800000u, 0xd65f03c0u },
    { "_ZNK11DeviceUtils20isHighDeviceLevelOS1Ev", 0x52800020u, 0xd65f03c0u },
    { "_ZNK11DeviceUtils14getDeviceLevelEv", 0x52800040u, 0xd65f03c0u },
    { "_ZNK11DeviceUtils14getRenderScaleEv", 0x1e2e1000u, 0xd65f03c0u },
};

static const struct rule_def RULES[34] = {
    { 1, 0, 8, 1, { 0, 0 }, { 0, 0 },
      { 0x36000000u, 0x94000000u, 0x94000000u, 0x52000017u, 0xf940d260u, 0xb5000000u, 0x14000000u, 0x2a1f03f7u },
      { 0xfff8001fu, 0xfc000000u, 0xfc000000u, 0xffffffffu, 0xffffffffu, 0xff00001fu, 0xfc000000u, 0xffffffffu },
      { { 3u, 0u, 0u, 0x52800037u } } },
    { 1, 0, 9, 1, { 0, 0 }, { 0, 0 },
      { 0xf9405268u, 0x710022ffu, 0x54000000u, 0x37000000u, 0xaa0803e0u, 0x94000000u, 0xf9405268u, 0x52a7f009u, 0xb900191fu },
      { 0xffffffffu, 0xffffffffu, 0xff000010u, 0xfff8001fu, 0xffffffffu, 0xfc000000u, 0xffffffffu, 0xffffffffu, 0xffffffffu },
      { { 3u, 0u, 0u, 0xd503201fu } } },
    { 1, 0, 9, 1, { 0, 0 }, { 0, 0 },
      { 0x94000000u, 0x94000000u, 0x36000000u, 0x94000000u, 0x94000000u, 0x37000000u, 0xf941a279u, 0xf941a668u, 0xeb08033fu },
      { 0xfc000000u, 0xfc000000u, 0xfff8001fu, 0xfc000000u, 0xfc000000u, 0xfff8001fu, 0xffffffffu, 0xffffffffu, 0xffffffffu },
      { { 5u, 0u, 0u, 0xd503201fu } } },
    { 1, 0, 9, 1, { 0, 0 }, { 0, 0 },
      { 0xf901a27au, 0x94000000u, 0x94000000u, 0x37000000u, 0xaa1303e0u, 0x94000000u, 0xb9801a68u, 0xf94bb269u, 0xf8687928u },
      { 0xffffffffu, 0xfc000000u, 0xfc000000u, 0xfff8001fu, 0xffffffffu, 0xfc000000u, 0xffffffffu, 0xffffffffu, 0xffffffffu },
      { { 3u, 0u, 0u, 0xd503201fu } } },
    { 1, 0, 11, 1, { 0, 0 }, { 0, 0 },
      { 0x94000000u, 0x94000000u, 0x36000000u, 0x94000000u, 0x94000000u, 0x37000000u, 0x52800300u, 0x94000000u, 0xb944c668u, 0xf9400beau, 0x910003e9u },
      { 0xfc000000u, 0xfc000000u, 0xfff8001fu, 0xfc000000u, 0xfc000000u, 0xfff8001fu, 0xffffffffu, 0xfc000000u, 0xffffffffu, 0xffffffffu, 0xffffffffu },
      { { 5u, 0u, 0u, 0xd503201fu } } },
    { 1, 0, 14, 1, { 0, 0 }, { 0, 0 },
      { 0xa9074ff4u, 0x910143fdu, 0xd53bd055u, 0xaa0103f3u, 0xaa0003f4u, 0xf94016a8u, 0xf9000fe8u, 0x94000000u, 0x94000000u, 0x37000000u, 0x94000000u, 0x94000000u, 0x37000000u, 0x910023e8u },
      { 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xfc000000u, 0xfc000000u, 0xfff8001fu, 0xfc000000u, 0xfc000000u, 0xfff8001fu, 0xffffffffu },
      { { 12u, 0u, 0u, 0xd503201fu } } },
    { 1, 0, 9, 1, { 0, 0 }, { 0, 0 },
      { 0x37000016u, 0x94000000u, 0x94000000u, 0x37000000u, 0xbd40a660u, 0xbd40b661u, 0x1e212800u, 0x1e211808u, 0xbd00ae68u },
      { 0xfff8001fu, 0xfc000000u, 0xfc000000u, 0xfff8001fu, 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffffffffu },
      { { 3u, 0u, 0u, 0xd503201fu } } },
    { 1, 0, 10, 1, { 0, 0 }, { 0, 0 },
      { 0xaa0003f3u, 0xaa0103f6u, 0x94000000u, 0x94000000u, 0x37000000u, 0xbd40a661u, 0xbd40b662u, 0x5296e2e8u, 0x72a71a28u, 0x1e222820u },
      { 0xffffffffu, 0xffffffffu, 0xfc000000u, 0xfc000000u, 0xfff8001fu, 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffffffffu },
      { { 4u, 0u, 0u, 0xd503201fu } } },
    { 1, 0, 8, 2, { 0, 0 }, { 0, 0 },
      { 0x34000000u, 0x92dfffe8u, 0xd503201fu, 0x10000001u, 0xf2e7f008u, 0x12800009u, 0xf900183fu, 0xa9002428u },
      { 0xff00001fu, 0xffffffffu, 0xffffffffu, 0x9f00001fu, 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffffffffu },
      { { 1u, 0u, 0u, 0xd2800048u }, { 4u, 0u, 0u, 0xf2e7f008u } } },
    { 1, 0, 12, 2, { 0, 0 }, { 0, 0 },
      { 0x37000016u, 0x94000000u, 0x94000000u, 0x37000000u, 0x94000000u, 0x94000000u, 0x37000000u, 0xbd40a660u, 0xbd40b661u, 0x1e212800u, 0x1e211808u, 0xbd00ae68u },
      { 0xfff8001fu, 0xfc000000u, 0xfc000000u, 0xfff8001fu, 0xfc000000u, 0xfc000000u, 0xfff8001fu, 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffffffffu },
      { { 3u, 0u, 0u, 0xd503201fu }, { 6u, 0u, 0u, 0xd503201fu } } },
    { 1, 0, 10, 2, { 0, 0 }, { 0, 0 },
      { 0x94000000u, 0x94000000u, 0x37000000u, 0x94000000u, 0x94000000u, 0x37000000u, 0xbd40a660u, 0xbd40b661u, 0x5296e2e8u, 0x72a71a28u },
      { 0xfc000000u, 0xfc000000u, 0xfff8001fu, 0xfc000000u, 0xfc000000u, 0xfff8001fu, 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffffffffu },
      { { 2u, 0u, 0u, 0xd503201fu }, { 5u, 0u, 0u, 0xd503201fu } } },
    { 1, 0, 7, 1, { 0, 0 }, { 0, 0 },
      { 0x94000000u, 0x94000000u, 0x39400268u, 0x7100011fu, 0x1a9f07e8u, 0x0a080008u, 0x36000008u },
      { 0xfc000000u, 0xfc000000u, 0xffc003ffu, 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xfff8001fu },
      { { 5u, 0u, 0u, 0xd503201fu } } },
    { 1, 0, 3, 1, { 0, 0 }, { 0, 0 },
      { 0x1e231000u, 0x1e241001u, 0x7200001fu },
      { 0xffffffffu, 0xffffffffu, 0xffffffffu },
      { { 2u, 0u, 0u, 0x3100041fu } } },
    { 1, 0, 3, 1, { 0, 0 }, { 0, 0 },
      { 0x1e2c1000u, 0x1e2f1001u, 0x7200001fu },
      { 0xffffffffu, 0xffffffffu, 0xffffffffu },
      { { 2u, 0u, 0u, 0x3100041fu } } },
    { 1, 0, 3, 1, { 0, 0 }, { 0, 0 },
      { 0x1e2e1000u, 0x1e201001u, 0x7200001fu },
      { 0xffffffffu, 0xffffffffu, 0xffffffffu },
      { { 2u, 0u, 0u, 0x3100041fu } } },
    { 1, 0, 3, 1, { 0, 0 }, { 0, 0 },
      { 0x52933348u, 0x528cccc9u, 0x7200001fu },
      { 0xffffffffu, 0xffffffffu, 0xffffffffu },
      { { 2u, 0u, 0u, 0x3100041fu } } },
    { 1, 0, 4, 1, { 0, 0 }, { 0, 0 },
      { 0x1e229000u, 0x1e231001u, 0x90000008u, 0x7200001fu },
      { 0xffffffffu, 0xffffffffu, 0x9f00001fu, 0xffffffffu },
      { { 3u, 0u, 0u, 0x3100041fu } } },
    { 2, 0, 10, 1, { 0, 0 }, { 0, 0 },
      { 0x94000000u, 0xaa0003e1u, 0x94000000u, 0xf100001fu, 0x54000000u, 0xf85f03a1u, 0xf85e83a2u, 0x94000000u, 0xaa1603e0u, 0x14000000u },
      { 0xfc000000u, 0xffffffffu, 0xfc000000u, 0xffc003ffu, 0xff000010u, 0xffffffffu, 0xffffffffu, 0xfc000000u, 0xffffffffu, 0xfc000000u },
      { { 3u, 1u, 1u, 0xf100001fu } } },
    { 2, 0, 13, 1, { 0, 0 }, { 0, 0 },
      { 0xf85f83a0u, 0xb840f001u, 0x8b1c8021u, 0x94000000u, 0xaa0003e1u, 0x94000000u, 0xf100001fu, 0x54000000u, 0xf85f83a0u, 0xb840f001u, 0x8b1c8021u, 0xb840f022u, 0x8b1c8042u },
      { 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xfc000000u, 0xffffffffu, 0xfc000000u, 0xffc003ffu, 0xff000010u, 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffffffffu },
      { { 6u, 1u, 1u, 0xf100001fu } } },
    { 2, 0, 6, 1, { 0, 0 }, { 0, 0 },
      { 0x14000000u, 0xf85403a0u, 0xf100001fu, 0x54000000u, 0xf85503a1u, 0xf9403f40u },
      { 0xfc000000u, 0xffffffffu, 0xffc003ffu, 0xff000010u, 0xffffffffu, 0xffffffffu },
      { { 2u, 1u, 1u, 0xf100001fu } } },
    { 2, 1, 3, 2, { 0, 0 }, { 0, 0 },
      { 0xf8407001u, 0xb100043fu, 0x540000a0u },
      { 0xffffffffu, 0xffffffffu, 0xfffffffeu },
      { { 1u, 0u, 2u, 0xf1000c3fu }, { 2u, 2u, 2u, 0x00000000u } } },
    { 2, 2, 3, 2, { 0, 0 }, { 0, 0 },
      { 0xf8407001u, 0xb100043fu, 0x540000a0u },
      { 0xffffffffu, 0xffffffffu, 0xfffffffeu },
      { { 1u, 0u, 2u, 0xf1000c3fu }, { 2u, 2u, 2u, 0x00000000u } } },
    { 2, 1, 3, 1, { 0, 0 }, { 0, 0 },
      { 0xd10041efu, 0xd2800100u, 0xaa0003e2u },
      { 0xffffffffu, 0xffffffffu, 0xffffffffu },
      { { 1u, 6u, 2u, 0x00000000u } } },
    { 2, 2, 4, 1, { 0, 0 }, { 0, 0 },
      { 0xaa0f03fdu, 0xd10041efu, 0xd2800100u, 0xaa0003e2u },
      { 0xffffffffu, 0xffffffffu, 0xffffffffu, 0xffffffffu },
      { { 1u, 6u, 2u, 0x00000001u } } },
    { 2, 1, 5, 1, { 0, 0 }, { 0, 0 },
      { 0x37200003u, 0x94000000u, 0x37200000u, 0xf85f83a0u, 0xb840f001u },
      { 0xfff8001fu, 0xfc000000u, 0xfff8001fu, 0xffffffffu, 0xffffffffu },
      { { 3u, 4u, 2u, 0xfffffffdu } } },
    { 2, 1, 3, 1, { 0, 0 }, { 0, 0 },
      { 0x94000000u, 0x94000013u, 0xd27c0001u },
      { 0xfc000000u, 0xffffffffu, 0xffffffffu },
      { { 1u, 0u, 2u, 0x9100c2c0u } } },
    { 2, 1, 3, 1, { 1, 0 }, { 4, 0 },
      { 0x14000000u, 0x94000000u, 0x37200000u },
      { 0xfc000000u, 0xfc000000u, 0xfff8001fu },
      { { 1u, 4u, 2u, 0x00000001u } } },
    { 2, 1, 4, 1, { 2, 0 }, { 4, 3 },
      { 0x94000000u, 0x37200000u, 0x94000000u, 0x37200000u },
      { 0xfc000000u, 0xfff8001fu, 0xfc000000u, 0xfff8001fu },
      { { 2u, 4u, 2u, 0x00000001u } } },
    { 2, 1, 3, 1, { 1, 0 }, { 4, 0 },
      { 0x37200000u, 0x94000000u, 0x36200000u },
      { 0xfff8001fu, 0xfc000000u, 0xfff8001fu },
      { { 1u, 3u, 2u, 0x00000002u } } },
    { 2, 2, 3, 1, { 0, 0 }, { 0, 0 },
      { 0x54000000u, 0x97ff795fu, 0x94000000u },
      { 0xff000010u, 0xffffffffu, 0xfc000000u },
      { { 1u, 4u, 2u, 0xfffffff8u } } },
    { 2, 2, 3, 2, { 0, 0 }, { 0, 0 },
      { 0xaa0f03fdu, 0x97f71877u, 0x36200060u },
      { 0xffffffffu, 0xffffffffu, 0xffffffffu },
      { { 1u, 7u, 2u, 0x00000002u }, { 2u, 5u, 2u, 0x00000009u } } },
    { 2, 2, 3, 1, { 1, 0 }, { 4, 0 },
      { 0x14000000u, 0x94000000u, 0x37200000u },
      { 0xfc000000u, 0xfc000000u, 0xfff8001fu },
      { { 1u, 0u, 2u, 0x9100c2c0u } } },
    { 2, 2, 4, 1, { 2, 0 }, { 4, 3 },
      { 0x94000000u, 0x37200000u, 0x94000000u, 0x37200000u },
      { 0xfc000000u, 0xfff8001fu, 0xfc000000u, 0xfff8001fu },
      { { 2u, 0u, 2u, 0x9100c2c0u } } },
    { 2, 2, 3, 1, { 1, 0 }, { 4, 0 },
      { 0x37200000u, 0x94000000u, 0x36200000u },
      { 0xfff8001fu, 0xfc000000u, 0xfff8001fu },
      { { 1u, 0u, 2u, 0x9100c2c0u } } },
};

#endif
