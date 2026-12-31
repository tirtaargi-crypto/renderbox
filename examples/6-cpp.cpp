#include <cstdio>
#include <cstdlib>
#include <cmath>
#include <string>
#include <vector>
#ifdef _WIN32
#define popen _popen
#define pclose _pclose
#define MODE "wb"
#else
#define MODE "w"
#endif
int main() {
  auto env = [](const char* k) { return std::string(std::getenv(k)); };
  int W = std::stoi(env("WIDTH")), H = std::stoi(env("HEIGHT")), F = std::stoi(env("FPS")), S = std::stoi(env("SECONDS"));
  std::string cmd = "\"" + env("FFMPEG") + "\" -y -f rawvideo -pix_fmt rgb24 -s " + std::to_string(W) + "x" + std::to_string(H) +
                    " -r " + std::to_string(F) + " -i - -pix_fmt yuv420p \"" + env("OUT") + "\"";
  FILE* p = popen(cmd.c_str(), MODE);
  std::vector<unsigned char> img(W * H * 3);
  for (int i = 0; i < F * S; i++) {
    double r = 120 + 60 * std::sin(i * 6.283 / F);
    for (int y = 0; y < H; y++)
      for (int x = 0; x < W; x++) {
        bool in = std::hypot(x - W / 2, y - H / 2) < r;
        unsigned char* c = &img[(y * W + x) * 3];
        c[0] = in ? 255 : 43; c[1] = in ? 71 : 47; c[2] = in ? 19 : 224;
      }
    fwrite(img.data(), 1, img.size(), p);
  }
  return pclose(p) == 0 ? 0 : 1;
}
